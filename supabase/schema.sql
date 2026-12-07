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
    rotate_on_use BOOLEAN NOT NULL DEFAULT TRUE,
    rotation_interval_seconds INTEGER NOT NULL DEFAULT 10,
    previous_token_code TEXT,
    previous_token_valid_until TIMESTAMPTZ,
    last_rotated_reason TEXT NOT NULL DEFAULT 'init',
    note TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Migrasi aman jika tabel sudah pernah dibuat dari versi schema sebelumnya
ALTER TABLE public.app_activation_tokens
    ADD COLUMN IF NOT EXISTS auto_rotate BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE public.app_activation_tokens
    ADD COLUMN IF NOT EXISTS rotate_on_use BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE public.app_activation_tokens
    ADD COLUMN IF NOT EXISTS rotation_interval_seconds INTEGER NOT NULL DEFAULT 10;
ALTER TABLE public.app_activation_tokens
    ADD COLUMN IF NOT EXISTS previous_token_code TEXT;
ALTER TABLE public.app_activation_tokens
    ADD COLUMN IF NOT EXISTS previous_token_valid_until TIMESTAMPTZ;
ALTER TABLE public.app_activation_tokens
    ADD COLUMN IF NOT EXISTS last_rotated_reason TEXT NOT NULL DEFAULT 'init';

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
DROP FUNCTION IF EXISTS public.admin_set_active_token(TEXT, BOOLEAN, TEXT, BOOLEAN, INTEGER, BOOLEAN);

-- 5. RPC Publik: Ambil token aktif (otomatis rotasi random sesuai interval jika auto_rotate=TRUE;
--    p_force_rotate=TRUE hanya dihormati untuk admin authenticated agar anon tidak bisa acak paksa)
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
    v_force_rotate BOOLEAN := COALESCE(p_force_rotate, FALSE)
        AND auth.role() = 'authenticated'
        AND auth.uid() IS NOT NULL;
BEGIN
    -- Kunci transaksi singkat agar 2 browser yang refresh bersamaan tidak menghasilkan token ganda
    PERFORM pg_advisory_xact_lock(902102026);

    SELECT id, token_code, is_active, auto_rotate, rotate_on_use, rotation_interval_seconds, last_rotated_reason, updated_at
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
            'rotate_on_use', FALSE,
            'rotation_interval_seconds', 10,
            'seconds_until_next_rotation', 0,
            'last_rotated_reason', NULL,
            'updated_at', NULL
        );
    END IF;

    v_interval_sec := LEAST(86400, GREATEST(3, COALESCE(v_row.rotation_interval_seconds, 10)));
    v_elapsed := EXTRACT(EPOCH FROM (v_now - v_row.updated_at));

    IF v_force_rotate OR (v_row.auto_rotate AND v_elapsed >= v_interval_sec) THEN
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
            previous_token_code = CASE WHEN v_force_rotate THEN NULL ELSE v_row.token_code END,
            previous_token_valid_until = CASE
                WHEN v_force_rotate THEN NULL
                ELSE v_now + MAKE_INTERVAL(secs => LEAST(v_interval_sec, 15))
            END,
            token_code = v_new_token,
            last_rotated_reason = CASE WHEN v_force_rotate THEN 'manual' ELSE 'timer' END,
            updated_at = v_now
        WHERE id = v_row.id;

        v_row.token_code := v_new_token;
        v_row.last_rotated_reason := CASE WHEN v_force_rotate THEN 'manual' ELSE 'timer' END;
        v_row.updated_at := v_now;
        v_remaining := v_interval_sec;
    ELSE
        v_remaining := GREATEST(1, CEIL(v_interval_sec - v_elapsed)::INTEGER);
    END IF;

    RETURN jsonb_build_object(
        'active', TRUE,
        'token', v_row.token_code,
        'auto_rotate', v_row.auto_rotate,
        'rotate_on_use', COALESCE(v_row.rotate_on_use, TRUE),
        'rotation_interval_seconds', v_interval_sec,
        'seconds_until_next_rotation', v_remaining,
        'last_rotated_reason', COALESCE(v_row.last_rotated_reason, 'init'),
        'updated_at', v_row.updated_at
    );
END;
$$;

-- 6. RPC Publik: Verifikasi kode aktivasi awal dari aplikasi Android (1x per perangkat baru)
--    Jika rotate_on_use = TRUE (default), token langsung diganti acak secara atomik begitu dipakai.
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
    v_new_token TEXT;
    v_token_rotated BOOLEAN := FALSE;
BEGIN
    IF v_clean_device = '' THEN
        RETURN jsonb_build_object(
            'valid', FALSE,
            'status', 'invalid_device',
            'message', 'ID perangkat tidak valid.'
        );
    END IF;

    -- Kunci transaksi agar 2 perangkat yang mengirim token sama bersamaan tidak bisa lolos keduanya
    PERFORM pg_advisory_xact_lock(902102026);

    SELECT device_id, is_revoked, activated_token, activated_at, last_verified_at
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

    -- Idempoten singkat (60 detik) jika perangkat yang SAMA mengulang request karena timeout jaringan
    IF FOUND
        AND NOT v_existing_device.is_revoked
        AND UPPER(BTRIM(COALESCE(v_existing_device.activated_token, ''))) = v_clean_token
        AND v_existing_device.last_verified_at >= v_now - INTERVAL '60 seconds' THEN
        RETURN jsonb_build_object(
            'valid', TRUE,
            'status', 'activated',
            'device_id', v_clean_device,
            'activated_at', v_existing_device.activated_at,
            'token_rotated', FALSE,
            'message', 'Perangkat berhasil diverifikasi permanen.'
        );
    END IF;

    -- Pastikan auto-rotasi terbaru sudah dievaluasi sebelum pencocokan
    PERFORM public.get_active_app_token(FALSE);

    SELECT id, token_code, rotate_on_use, previous_token_code, previous_token_valid_until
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
        -- Jeda toleransi singkat untuk token hasil rotasi timer yang BELUM dipakai siapapun
        v_matched_token := v_active_token.previous_token_code;
    ELSE
        RETURN jsonb_build_object(
            'valid', FALSE,
            'status', 'invalid_token',
            'message', 'Kode verifikasi salah, sudah dipakai, atau kedaluwarsa. Lihat token terbaru di layar monitor.'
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

    -- Langsung ganti token secara otomatis setelah dipakai (tanpa grace period agar 1 token = 1 perangkat)
    IF COALESCE(v_active_token.rotate_on_use, TRUE) THEN
        LOOP
            v_new_token := public.generate_random_cbt_token(5);
            EXIT WHEN v_new_token <> v_active_token.token_code
                AND (v_active_token.previous_token_code IS NULL OR v_new_token <> v_active_token.previous_token_code)
                AND NOT EXISTS (
                    SELECT 1 FROM public.app_activation_tokens t
                    WHERE t.token_code = v_new_token AND t.id <> v_active_token.id
                );
        END LOOP;

        UPDATE public.app_activation_tokens
        SET
            token_code = v_new_token,
            previous_token_code = NULL,
            previous_token_valid_until = NULL,
            last_rotated_reason = 'used',
            updated_at = v_now
        WHERE id = v_active_token.id;

        v_token_rotated := TRUE;
    END IF;

    RETURN jsonb_build_object(
        'valid', TRUE,
        'status', 'activated',
        'device_id', v_clean_device,
        'activated_at', v_now,
        'token_rotated', v_token_rotated,
        'message', 'Perangkat berhasil diverifikasi permanen.'
    );
END;
$$;

-- 7. RPC Admin (hanya user authenticated): Atur token, aktif/jeda, auto-rotasi timer, dan rotasi setelah dipakai
CREATE OR REPLACE FUNCTION public.admin_set_active_token(
    p_new_token TEXT,
    p_is_active BOOLEAN DEFAULT TRUE,
    p_note TEXT DEFAULT '',
    p_auto_rotate BOOLEAN DEFAULT TRUE,
    p_rotation_interval_seconds INTEGER DEFAULT 10,
    p_rotate_on_use BOOLEAN DEFAULT TRUE
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_clean_token TEXT := UPPER(BTRIM(COALESCE(p_new_token, '')));
    v_interval INTEGER := LEAST(86400, GREATEST(3, COALESCE(p_rotation_interval_seconds, 10)));
    v_rotate_on_use BOOLEAN := COALESCE(p_rotate_on_use, TRUE);
    v_now TIMESTAMPTZ := CLOCK_TIMESTAMP();
    v_result RECORD;
BEGIN
    IF auth.role() <> 'authenticated' THEN
        RAISE EXCEPTION 'Unauthorized: admin login required';
    END IF;

    PERFORM pg_advisory_xact_lock(902102026);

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
        rotate_on_use,
        rotation_interval_seconds,
        previous_token_code,
        previous_token_valid_until,
        last_rotated_reason,
        note,
        updated_at
    )
    VALUES (
        v_clean_token,
        p_is_active,
        p_auto_rotate,
        v_rotate_on_use,
        v_interval,
        NULL,
        NULL,
        'manual',
        COALESCE(p_note, ''),
        v_now
    )
    ON CONFLICT (token_code) DO UPDATE
    SET is_active = EXCLUDED.is_active,
        auto_rotate = EXCLUDED.auto_rotate,
        rotate_on_use = EXCLUDED.rotate_on_use,
        rotation_interval_seconds = EXCLUDED.rotation_interval_seconds,
        previous_token_code = NULL,
        previous_token_valid_until = NULL,
        last_rotated_reason = 'manual',
        note = EXCLUDED.note,
        updated_at = v_now
    RETURNING id, token_code, is_active, auto_rotate, rotate_on_use, rotation_interval_seconds, last_rotated_reason, note, updated_at
    INTO v_result;

    RETURN jsonb_build_object(
        'id', v_result.id,
        'token', v_result.token_code,
        'is_active', v_result.is_active,
        'auto_rotate', v_result.auto_rotate,
        'rotate_on_use', v_result.rotate_on_use,
        'rotation_interval_seconds', v_result.rotation_interval_seconds,
        'last_rotated_reason', v_result.last_rotated_reason,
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

REVOKE ALL ON FUNCTION public.admin_set_active_token(TEXT, BOOLEAN, TEXT, BOOLEAN, INTEGER, BOOLEAN) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.admin_set_active_token(TEXT, BOOLEAN, TEXT, BOOLEAN, INTEGER, BOOLEAN) TO authenticated;

-- 9. Data awal token default (hanya disisipkan jika tabel masih kosong agar migrasi ulang aman)
INSERT INTO public.app_activation_tokens (token_code, is_active, auto_rotate, rotate_on_use, rotation_interval_seconds, last_rotated_reason, note)
SELECT 'VHW4F', TRUE, TRUE, TRUE, 10, 'init', 'Token auto-rotasi random 10 detik + ganti setelah dipakai'
WHERE NOT EXISTS (SELECT 1 FROM public.app_activation_tokens)
ON CONFLICT (token_code) DO NOTHING;

-- ============================================================================
-- 10. Remote Config & In-App Auto-Updater (Update APK tanpa uninstall +
--     ubah URL CBT / URL token / pengumuman / maintenance tanpa update APK)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.app_remote_config (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    latest_version_code INTEGER NOT NULL DEFAULT 1,
    latest_version_name TEXT NOT NULL DEFAULT '1.0',
    min_supported_version_code INTEGER NOT NULL DEFAULT 1,
    apk_download_url TEXT NOT NULL DEFAULT '',
    release_notes TEXT NOT NULL DEFAULT '',
    force_update BOOLEAN NOT NULL DEFAULT FALSE,
    cbt_portal_url TEXT NOT NULL DEFAULT 'http://cbt1.sman2tuban.sch.id',
    supervisor_token_url TEXT NOT NULL DEFAULT 'http://piket.sman2tuban.sch.id/cbt/cek_token.php',
    announcement_text TEXT NOT NULL DEFAULT '',
    maintenance_mode BOOLEAN NOT NULL DEFAULT FALSE,
    maintenance_message TEXT NOT NULL DEFAULT 'Aplikasi CBT sedang dalam pemeliharaan. Silakan tunggu instruksi pengawas.',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.app_remote_config ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Admin authenticated full access remote config" ON public.app_remote_config;

CREATE POLICY "Admin authenticated full access remote config"
    ON public.app_remote_config
    FOR ALL
    TO authenticated
    USING (TRUE)
    WITH CHECK (TRUE);

INSERT INTO public.app_remote_config (
    id,
    latest_version_code,
    latest_version_name,
    min_supported_version_code,
    apk_download_url,
    release_notes,
    force_update,
    cbt_portal_url,
    supervisor_token_url,
    announcement_text,
    maintenance_mode,
    maintenance_message
)
VALUES (
    1,
    1,
    '1.0',
    1,
    '',
    '',
    FALSE,
    'http://cbt1.sman2tuban.sch.id',
    'http://piket.sman2tuban.sch.id/cbt/cek_token.php',
    '',
    FALSE,
    'Aplikasi CBT sedang dalam pemeliharaan. Silakan tunggu instruksi pengawas.'
)
ON CONFLICT (id) DO NOTHING;

DROP FUNCTION IF EXISTS public.get_app_remote_config();

CREATE OR REPLACE FUNCTION public.get_app_remote_config()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_row RECORD;
BEGIN
    SELECT *
    INTO v_row
    FROM public.app_remote_config
    WHERE id = 1;

    IF NOT FOUND THEN
        RETURN jsonb_build_object(
            'latest_version_code', 1,
            'latest_version_name', '1.0',
            'min_supported_version_code', 1,
            'apk_download_url', '',
            'release_notes', '',
            'force_update', FALSE,
            'cbt_portal_url', 'http://cbt1.sman2tuban.sch.id',
            'supervisor_token_url', 'http://piket.sman2tuban.sch.id/cbt/cek_token.php',
            'announcement_text', '',
            'maintenance_mode', FALSE,
            'maintenance_message', 'Aplikasi CBT sedang dalam pemeliharaan. Silakan tunggu instruksi pengawas.',
            'updated_at', NOW()
        );
    END IF;

    RETURN jsonb_build_object(
        'latest_version_code', v_row.latest_version_code,
        'latest_version_name', v_row.latest_version_name,
        'min_supported_version_code', v_row.min_supported_version_code,
        'apk_download_url', COALESCE(v_row.apk_download_url, ''),
        'release_notes', COALESCE(v_row.release_notes, ''),
        'force_update', COALESCE(v_row.force_update, FALSE),
        'cbt_portal_url', COALESCE(NULLIF(BTRIM(v_row.cbt_portal_url), ''), 'http://cbt1.sman2tuban.sch.id'),
        'supervisor_token_url', COALESCE(NULLIF(BTRIM(v_row.supervisor_token_url), ''), 'http://piket.sman2tuban.sch.id/cbt/cek_token.php'),
        'announcement_text', COALESCE(v_row.announcement_text, ''),
        'maintenance_mode', COALESCE(v_row.maintenance_mode, FALSE),
        'maintenance_message', COALESCE(NULLIF(BTRIM(v_row.maintenance_message), ''), 'Aplikasi CBT sedang dalam pemeliharaan. Silakan tunggu instruksi pengawas.'),
        'updated_at', v_row.updated_at
    );
END;
$$;

DROP FUNCTION IF EXISTS public.admin_update_app_remote_config(
    INTEGER, TEXT, INTEGER, TEXT, TEXT, BOOLEAN, TEXT, TEXT, TEXT, BOOLEAN, TEXT
);

CREATE OR REPLACE FUNCTION public.admin_update_app_remote_config(
    p_latest_version_code INTEGER DEFAULT 1,
    p_latest_version_name TEXT DEFAULT '1.0',
    p_min_supported_version_code INTEGER DEFAULT 1,
    p_apk_download_url TEXT DEFAULT '',
    p_release_notes TEXT DEFAULT '',
    p_force_update BOOLEAN DEFAULT FALSE,
    p_cbt_portal_url TEXT DEFAULT 'http://cbt1.sman2tuban.sch.id',
    p_supervisor_token_url TEXT DEFAULT 'http://piket.sman2tuban.sch.id/cbt/cek_token.php',
    p_announcement_text TEXT DEFAULT '',
    p_maintenance_mode BOOLEAN DEFAULT FALSE,
    p_maintenance_message TEXT DEFAULT 'Aplikasi CBT sedang dalam pemeliharaan. Silakan tunggu instruksi pengawas.'
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_latest_code INTEGER := GREATEST(1, COALESCE(p_latest_version_code, 1));
    v_min_code INTEGER := GREATEST(1, LEAST(v_latest_code, COALESCE(p_min_supported_version_code, 1)));
    v_latest_name TEXT := COALESCE(NULLIF(BTRIM(p_latest_version_name), ''), '1.0');
    v_apk_url TEXT := BTRIM(COALESCE(p_apk_download_url, ''));
    v_cbt_url TEXT := COALESCE(NULLIF(BTRIM(p_cbt_portal_url), ''), 'http://cbt1.sman2tuban.sch.id');
    v_token_url TEXT := COALESCE(NULLIF(BTRIM(p_supervisor_token_url), ''), 'http://piket.sman2tuban.sch.id/cbt/cek_token.php');
    v_maint_msg TEXT := COALESCE(NULLIF(BTRIM(p_maintenance_message), ''), 'Aplikasi CBT sedang dalam pemeliharaan. Silakan tunggu instruksi pengawas.');
    v_now TIMESTAMPTZ := CLOCK_TIMESTAMP();
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Unauthorized: login admin diperlukan.' USING ERRCODE = '42501';
    END IF;

    IF v_apk_url <> '' AND v_apk_url !~* '^https?://' THEN
        RAISE EXCEPTION 'URL download APK harus diawali http:// atau https://';
    END IF;

    IF v_cbt_url !~* '^https?://' THEN
        RAISE EXCEPTION 'URL portal CBT harus diawali http:// atau https://';
    END IF;

    IF v_token_url !~* '^https?://' THEN
        RAISE EXCEPTION 'URL server token pengawas harus diawali http:// atau https://';
    END IF;

    INSERT INTO public.app_remote_config (
        id,
        latest_version_code,
        latest_version_name,
        min_supported_version_code,
        apk_download_url,
        release_notes,
        force_update,
        cbt_portal_url,
        supervisor_token_url,
        announcement_text,
        maintenance_mode,
        maintenance_message,
        updated_at
    )
    VALUES (
        1,
        v_latest_code,
        v_latest_name,
        v_min_code,
        v_apk_url,
        BTRIM(COALESCE(p_release_notes, '')),
        COALESCE(p_force_update, FALSE),
        v_cbt_url,
        v_token_url,
        BTRIM(COALESCE(p_announcement_text, '')),
        COALESCE(p_maintenance_mode, FALSE),
        v_maint_msg,
        v_now
    )
    ON CONFLICT (id) DO UPDATE
    SET latest_version_code = EXCLUDED.latest_version_code,
        latest_version_name = EXCLUDED.latest_version_name,
        min_supported_version_code = EXCLUDED.min_supported_version_code,
        apk_download_url = EXCLUDED.apk_download_url,
        release_notes = EXCLUDED.release_notes,
        force_update = EXCLUDED.force_update,
        cbt_portal_url = EXCLUDED.cbt_portal_url,
        supervisor_token_url = EXCLUDED.supervisor_token_url,
        announcement_text = EXCLUDED.announcement_text,
        maintenance_mode = EXCLUDED.maintenance_mode,
        maintenance_message = EXCLUDED.maintenance_message,
        updated_at = v_now;

    RETURN public.get_app_remote_config();
END;
$$;

REVOKE ALL ON FUNCTION public.get_app_remote_config() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_app_remote_config() TO anon, authenticated;

REVOKE ALL ON FUNCTION public.admin_update_app_remote_config(
    INTEGER, TEXT, INTEGER, TEXT, TEXT, BOOLEAN, TEXT, TEXT, TEXT, BOOLEAN, TEXT
) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.admin_update_app_remote_config(
    INTEGER, TEXT, INTEGER, TEXT, TEXT, BOOLEAN, TEXT, TEXT, TEXT, BOOLEAN, TEXT
) TO authenticated;
