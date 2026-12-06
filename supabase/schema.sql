-- ============================================================================
-- CBT SMADA / ExamBrow — Skema Supabase untuk Verifikasi Awal Perangkat (1x)
-- Mendukung Auto-Rotasi Token Random setiap 10 detik + Refresh Manual
-- Jalankan seluruh skrip ini di Supabase Dashboard -> SQL Editor -> Run
-- ============================================================================

-- 1. Tabel token aktivasi aplikasi (kode verifikasi awal standalone)
CREATE TABLE IF NOT EXISTS public.app_activation_tokens (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    token_code TEXT NOT NULL UNIQUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    auto_rotate BOOLEAN NOT NULL DEFAULT TRUE,
    rotation_interval_seconds INTEGER NOT NULL DEFAULT 10,
    previous_token_code TEXT,
    previous_token_valid_until TIMESTAMPTZ,
    note TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Migrasi aman jika tabel sudah pernah dibuat dari versi schema sebelumnya
ALTER TABLE public.app_activation_tokens
    ADD COLUMN IF NOT EXISTS auto_rotate BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE public.app_activation_tokens
    ADD COLUMN IF NOT EXISTS rotation_interval_seconds INTEGER NOT NULL DEFAULT 10;
ALTER TABLE public.app_activation_tokens
    ADD COLUMN IF NOT EXISTS previous_token_code TEXT;
ALTER TABLE public.app_activation_tokens
    ADD COLUMN IF NOT EXISTS previous_token_valid_until TIMESTAMPTZ;

-- 2. Tabel perangkat yang sudah terverifikasi (1 kali seumur hidup per device_id)
CREATE TABLE IF NOT EXISTS public.app_device_activations (
    device_id TEXT PRIMARY KEY,
    device_model TEXT NOT NULL DEFAULT '',
    device_label TEXT NOT NULL DEFAULT '',
    app_version TEXT NOT NULL DEFAULT '1.0',
    activated_token TEXT NOT NULL,
    is_revoked BOOLEAN NOT NULL DEFAULT FALSE,
    activated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_verified_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.app_device_activations
    ADD COLUMN IF NOT EXISTS device_label TEXT NOT NULL DEFAULT '';

-- Index untuk performa query admin
CREATE INDEX IF NOT EXISTS idx_app_activation_tokens_active
    ON public.app_activation_tokens (is_active, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_app_device_activations_activated_at
    ON public.app_device_activations (activated_at DESC);

-- 3. Aktifkan Row Level Security (RLS)
ALTER TABLE public.app_activation_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.app_device_activations ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Admin authenticated full access tokens" ON public.app_activation_tokens;
DROP POLICY IF EXISTS "Admin authenticated full access devices" ON public.app_device_activations;

CREATE POLICY "Admin authenticated full access tokens"
    ON public.app_activation_tokens
    FOR ALL
    TO authenticated
    USING (TRUE)
    WITH CHECK (TRUE);

CREATE POLICY "Admin authenticated full access devices"
    ON public.app_device_activations
    FOR ALL
    TO authenticated
    USING (TRUE)
    WITH CHECK (TRUE);

-- 4. Helper generator token random 5 karakter tanpa huruf/angka ambigu (0/O, 1/I/L)
CREATE OR REPLACE FUNCTION public.generate_random_cbt_token(p_length INTEGER DEFAULT 5)
RETURNS TEXT
LANGUAGE plpgsql
AS $$
DECLARE
    v_alphabet TEXT := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    v_alphabet_len INTEGER := 32;
    v_out TEXT := '';
    v_idx INTEGER;
    i INTEGER;
BEGIN
    FOR i IN 1..GREATEST(4, LEAST(p_length, 16)) LOOP
        v_idx := 1 + FLOOR(RANDOM() * v_alphabet_len)::INTEGER;
        IF v_idx > v_alphabet_len THEN
            v_idx := v_alphabet_len;
        END IF;
        v_out := v_out || SUBSTR(v_alphabet, v_idx, 1);
    END LOOP;
    RETURN v_out;
END;
$$;

-- Bersihkan overload lama jika pernah menjalankan versi sebelumnya
DROP FUNCTION IF EXISTS public.get_active_app_token();
DROP FUNCTION IF EXISTS public.get_active_app_token(BOOLEAN);
DROP FUNCTION IF EXISTS public.admin_set_active_token(TEXT, BOOLEAN, TEXT);
DROP FUNCTION IF EXISTS public.admin_set_active_token(TEXT, BOOLEAN, TEXT, BOOLEAN, INTEGER);

-- 5. RPC Publik: Ambil token aktif (otomatis rotasi random tiap 10 detik jika auto_rotate=TRUE,
--    atau langsung rotasi paksa saat p_force_rotate=TRUE dari tombol Refresh Manual)
CREATE OR REPLACE FUNCTION public.get_active_app_token(p_force_rotate BOOLEAN DEFAULT FALSE)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_row RECORD;
    v_interval_sec INTEGER;
    v_elapsed DOUBLE PRECISION;
    v_new_token TEXT;
    v_now TIMESTAMPTZ := CLOCK_TIMESTAMP();
    v_remaining INTEGER;
BEGIN
    -- Kunci transaksi singkat agar 2 browser yang refresh bersamaan tidak menghasilkan token ganda
    PERFORM pg_advisory_xact_lock(902102026);

    SELECT id, token_code, is_active, auto_rotate, rotation_interval_seconds, updated_at
    INTO v_row
    FROM public.app_activation_tokens
    WHERE is_active = TRUE
    ORDER BY updated_at DESC, id DESC
    LIMIT 1;

    IF NOT FOUND THEN
        RETURN jsonb_build_object(
            'active', FALSE,
            'token', NULL,
            'auto_rotate', FALSE,
            'rotation_interval_seconds', 10,
            'seconds_until_next_rotation', 0,
            'updated_at', NULL
        );
    END IF;

    v_interval_sec := LEAST(86400, GREATEST(3, COALESCE(v_row.rotation_interval_seconds, 10)));
    v_elapsed := EXTRACT(EPOCH FROM (v_now - v_row.updated_at));

    IF p_force_rotate OR (v_row.auto_rotate AND v_elapsed >= v_interval_sec) THEN
        LOOP
            v_new_token := public.generate_random_cbt_token(5);
            EXIT WHEN v_new_token <> v_row.token_code
                AND NOT EXISTS (
                    SELECT 1 FROM public.app_activation_tokens t
                    WHERE t.token_code = v_new_token AND t.id <> v_row.id
                );
        END LOOP;

        UPDATE public.app_activation_tokens
        SET
            previous_token_code = CASE WHEN p_force_rotate THEN NULL ELSE v_row.token_code END,
            previous_token_valid_until = CASE
                WHEN p_force_rotate THEN NULL
                ELSE v_now + MAKE_INTERVAL(secs => LEAST(v_interval_sec, 15))
            END,
            token_code = v_new_token,
            updated_at = v_now
        WHERE id = v_row.id;

        v_row.token_code := v_new_token;
        v_row.updated_at := v_now;
        v_remaining := v_interval_sec;
    ELSE
        v_remaining := GREATEST(1, CEIL(v_interval_sec - v_elapsed)::INTEGER);
    END IF;

    RETURN jsonb_build_object(
        'active', TRUE,
        'token', v_row.token_code,
        'auto_rotate', v_row.auto_rotate,
        'rotation_interval_seconds', v_interval_sec,
        'seconds_until_next_rotation', v_remaining,
        'updated_at', v_row.updated_at
    );
END;
$$;

-- 6. RPC Publik: Verifikasi kode aktivasi awal dari aplikasi Android (1x per perangkat baru)
CREATE OR REPLACE FUNCTION public.verify_device_activation(
    p_token TEXT,
    p_device_id TEXT,
    p_device_model TEXT DEFAULT '',
    p_app_version TEXT DEFAULT '1.0'
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_clean_token TEXT := UPPER(BTRIM(COALESCE(p_token, '')));
    v_clean_device TEXT := BTRIM(COALESCE(p_device_id, ''));
    v_clean_model TEXT := BTRIM(COALESCE(p_device_model, ''));
    v_clean_version TEXT := COALESCE(NULLIF(BTRIM(p_app_version), ''), '1.0');
    v_active_token RECORD;
    v_existing_device RECORD;
    v_now TIMESTAMPTZ := CLOCK_TIMESTAMP();
    v_matched_token TEXT;
BEGIN
    IF v_clean_device = '' THEN
        RETURN jsonb_build_object(
            'valid', FALSE,
            'status', 'invalid_device',
            'message', 'ID perangkat tidak valid.'
        );
    END IF;

    SELECT device_id, is_revoked, activated_at
    INTO v_existing_device
    FROM public.app_device_activations
    WHERE device_id = v_clean_device;

    IF FOUND AND v_existing_device.is_revoked THEN
        RETURN jsonb_build_object(
            'valid', FALSE,
            'status', 'revoked',
            'message', 'Perangkat ini diblokir oleh admin. Hubungi pengelola aplikasi.'
        );
    END IF;

    IF v_clean_token = '' THEN
        RETURN jsonb_build_object(
            'valid', FALSE,
            'status', 'empty_token',
            'message', 'Masukkan kode verifikasi awal terlebih dahulu.'
        );
    END IF;

    -- Pastikan auto-rotasi terbaru sudah dievaluasi sebelum pencocokan
    PERFORM public.get_active_app_token(FALSE);

    SELECT token_code, previous_token_code, previous_token_valid_until
    INTO v_active_token
    FROM public.app_activation_tokens
    WHERE is_active = TRUE
    ORDER BY updated_at DESC, id DESC
    LIMIT 1;

    IF NOT FOUND THEN
        RETURN jsonb_build_object(
            'valid', FALSE,
            'status', 'inactive',
            'message', 'Verifikasi perangkat sedang dinonaktifkan oleh admin.'
        );
    END IF;

    IF UPPER(BTRIM(v_active_token.token_code)) = v_clean_token THEN
        v_matched_token := v_active_token.token_code;
    ELSIF v_active_token.previous_token_code IS NOT NULL
        AND v_active_token.previous_token_valid_until IS NOT NULL
        AND v_now <= v_active_token.previous_token_valid_until
        AND UPPER(BTRIM(v_active_token.previous_token_code)) = v_clean_token THEN
        -- Jeda toleransi 10 detik ketika siswa sedang mengetik tepat saat token berganti otomatis
        v_matched_token := v_active_token.previous_token_code;
    ELSE
        RETURN jsonb_build_object(
            'valid', FALSE,
            'status', 'invalid_token',
            'message', 'Kode verifikasi salah atau sudah kedaluwarsa. Lihat token terbaru di layar monitor.'
        );
    END IF;

    INSERT INTO public.app_device_activations (
        device_id,
        device_model,
        app_version,
        activated_token,
        is_revoked,
        activated_at,
        last_verified_at
    )
    VALUES (
        v_clean_device,
        v_clean_model,
        v_clean_version,
        v_matched_token,
        FALSE,
        v_now,
        v_now
    )
    ON CONFLICT (device_id) DO UPDATE
    SET
        device_model = EXCLUDED.device_model,
        app_version = EXCLUDED.app_version,
        activated_token = EXCLUDED.activated_token,
        last_verified_at = v_now;

    RETURN jsonb_build_object(
        'valid', TRUE,
        'status', 'activated',
        'device_id', v_clean_device,
        'activated_at', v_now,
        'message', 'Perangkat berhasil diverifikasi permanen.'
    );
END;
$$;

-- 7. RPC Admin (hanya user authenticated): Atur token, aktif/jeda, dan mode auto-rotasi 10s
CREATE OR REPLACE FUNCTION public.admin_set_active_token(
    p_new_token TEXT,
    p_is_active BOOLEAN DEFAULT TRUE,
    p_note TEXT DEFAULT '',
    p_auto_rotate BOOLEAN DEFAULT TRUE,
    p_rotation_interval_seconds INTEGER DEFAULT 10
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_clean_token TEXT := UPPER(BTRIM(COALESCE(p_new_token, '')));
    v_interval INTEGER := LEAST(86400, GREATEST(3, COALESCE(p_rotation_interval_seconds, 10)));
    v_now TIMESTAMPTZ := CLOCK_TIMESTAMP();
    v_result RECORD;
BEGIN
    IF auth.role() <> 'authenticated' THEN
        RAISE EXCEPTION 'Unauthorized: admin login required';
    END IF;

    IF v_clean_token = '' THEN
        v_clean_token := public.generate_random_cbt_token(5);
    END IF;

    IF p_is_active THEN
        UPDATE public.app_activation_tokens
        SET is_active = FALSE,
            updated_at = v_now
        WHERE is_active = TRUE;
    END IF;

    INSERT INTO public.app_activation_tokens (
        token_code,
        is_active,
        auto_rotate,
        rotation_interval_seconds,
        previous_token_code,
        previous_token_valid_until,
        note,
        updated_at
    )
    VALUES (
        v_clean_token,
        p_is_active,
        p_auto_rotate,
        v_interval,
        NULL,
        NULL,
        COALESCE(p_note, ''),
        v_now
    )
    ON CONFLICT (token_code) DO UPDATE
    SET is_active = EXCLUDED.is_active,
        auto_rotate = EXCLUDED.auto_rotate,
        rotation_interval_seconds = EXCLUDED.rotation_interval_seconds,
        previous_token_code = NULL,
        previous_token_valid_until = NULL,
        note = EXCLUDED.note,
        updated_at = v_now
    RETURNING id, token_code, is_active, auto_rotate, rotation_interval_seconds, note, updated_at
    INTO v_result;

    RETURN jsonb_build_object(
        'id', v_result.id,
        'token', v_result.token_code,
        'is_active', v_result.is_active,
        'auto_rotate', v_result.auto_rotate,
        'rotation_interval_seconds', v_result.rotation_interval_seconds,
        'note', v_result.note,
        'updated_at', v_result.updated_at
    );
END;
$$;

-- 8. RPC Publik: Cek status perangkat real-time (untuk menegakkan Blokir / Pulihkan / Hapus dari Admin Panel)
DROP FUNCTION IF EXISTS public.check_device_status(TEXT);

CREATE OR REPLACE FUNCTION public.check_device_status(p_device_id TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_clean_device TEXT := BTRIM(COALESCE(p_device_id, ''));
    v_row RECORD;
    v_now TIMESTAMPTZ := CLOCK_TIMESTAMP();
BEGIN
    IF v_clean_device = '' THEN
        RETURN jsonb_build_object(
            'exists', FALSE,
            'activated', FALSE,
            'revoked', FALSE,
            'message', 'ID perangkat tidak valid.'
        );
    END IF;

    SELECT device_id, is_revoked, activated_at, device_label
    INTO v_row
    FROM public.app_device_activations
    WHERE device_id = v_clean_device;

    IF NOT FOUND THEN
        RETURN jsonb_build_object(
            'exists', FALSE,
            'activated', FALSE,
            'revoked', FALSE,
            'message', 'Aktivasi perangkat ini telah dihapus/direset oleh admin. Silakan verifikasi ulang.'
        );
    END IF;

    UPDATE public.app_device_activations
    SET last_verified_at = v_now
    WHERE device_id = v_clean_device;

    IF v_row.is_revoked THEN
        RETURN jsonb_build_object(
            'exists', TRUE,
            'activated', FALSE,
            'revoked', TRUE,
            'device_label', COALESCE(v_row.device_label, ''),
            'message', 'Perangkat ini diblokir oleh admin. Hubungi pengelola aplikasi.'
        );
    END IF;

    RETURN jsonb_build_object(
        'exists', TRUE,
        'activated', TRUE,
        'revoked', FALSE,
        'activated_at', v_row.activated_at,
        'device_label', COALESCE(v_row.device_label, ''),
        'message', 'Perangkat terverifikasi aktif.'
    );
END;
$$;

-- Hak akses eksekusi RPC
REVOKE ALL ON FUNCTION public.generate_random_cbt_token(INTEGER) FROM PUBLIC;

REVOKE ALL ON FUNCTION public.get_active_app_token(BOOLEAN) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_active_app_token(BOOLEAN) TO anon, authenticated;

REVOKE ALL ON FUNCTION public.verify_device_activation(TEXT, TEXT, TEXT, TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.verify_device_activation(TEXT, TEXT, TEXT, TEXT) TO anon, authenticated;

REVOKE ALL ON FUNCTION public.check_device_status(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.check_device_status(TEXT) TO anon, authenticated;

REVOKE ALL ON FUNCTION public.admin_set_active_token(TEXT, BOOLEAN, TEXT, BOOLEAN, INTEGER) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.admin_set_active_token(TEXT, BOOLEAN, TEXT, BOOLEAN, INTEGER) TO authenticated;

-- 9. Data awal token default dengan auto_rotate = TRUE setiap 10 detik
INSERT INTO public.app_activation_tokens (token_code, is_active, auto_rotate, rotation_interval_seconds, note)
VALUES ('VHW4F', TRUE, TRUE, 10, 'Token auto-rotasi random 10 detik')
ON CONFLICT (token_code) DO UPDATE
SET auto_rotate = TRUE,
    rotation_interval_seconds = 10;
