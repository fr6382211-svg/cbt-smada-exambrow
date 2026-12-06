-- ============================================================================
-- CBT SMADA / ExamBrow — Skema Supabase untuk Verifikasi Awal Perangkat (1x)
-- Jalankan seluruh skrip ini di Supabase Dashboard -> SQL Editor -> Run
-- ============================================================================

-- 1. Tabel token aktivasi aplikasi (kode verifikasi awal standalone)
CREATE TABLE IF NOT EXISTS public.app_activation_tokens (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    token_code TEXT NOT NULL UNIQUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    note TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Tabel perangkat yang sudah terverifikasi (1 kali seumur hidup per device_id)
CREATE TABLE IF NOT EXISTS public.app_device_activations (
    device_id TEXT PRIMARY KEY,
    device_model TEXT NOT NULL DEFAULT '',
    app_version TEXT NOT NULL DEFAULT '1.0',
    activated_token TEXT NOT NULL,
    is_revoked BOOLEAN NOT NULL DEFAULT FALSE,
    activated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_verified_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Index untuk performa query admin
CREATE INDEX IF NOT EXISTS idx_app_activation_tokens_active
    ON public.app_activation_tokens (is_active, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_app_device_activations_activated_at
    ON public.app_device_activations (activated_at DESC);

-- 3. Aktifkan Row Level Security (RLS)
ALTER TABLE public.app_activation_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.app_device_activations ENABLE ROW LEVEL SECURITY;

-- Hapus policy lama jika re-run
DROP POLICY IF EXISTS "Admin authenticated full access tokens" ON public.app_activation_tokens;
DROP POLICY IF EXISTS "Admin authenticated full access devices" ON public.app_device_activations;

-- Hanya pengguna yang login via Supabase Auth (JWT terverifikasi JWKS) yang bisa membaca/mengelola tabel langsung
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

-- 4. RPC Publik: Ambil token aktif untuk halaman Monitor Token CBT (auto-refresh 10 detik)
CREATE OR REPLACE FUNCTION public.get_active_app_token()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_row RECORD;
BEGIN
    SELECT token_code, is_active, updated_at
    INTO v_row
    FROM public.app_activation_tokens
    WHERE is_active = TRUE
    ORDER BY updated_at DESC, id DESC
    LIMIT 1;

    IF NOT FOUND THEN
        RETURN jsonb_build_object(
            'active', FALSE,
            'token', NULL,
            'updated_at', NULL
        );
    END IF;

    RETURN jsonb_build_object(
        'active', TRUE,
        'token', v_row.token_code,
        'updated_at', v_row.updated_at
    );
END;
$$;

-- 5. RPC Publik: Verifikasi kode aktivasi awal dari aplikasi Android (1x per perangkat baru)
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

    SELECT token_code
    INTO v_active_token
    FROM public.app_activation_tokens
    WHERE is_active = TRUE
      AND UPPER(BTRIM(token_code)) = v_clean_token
    ORDER BY updated_at DESC, id DESC
    LIMIT 1;

    IF NOT FOUND THEN
        RETURN jsonb_build_object(
            'valid', FALSE,
            'status', 'invalid_token',
            'message', 'Kode verifikasi salah atau sudah tidak aktif.'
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
        v_active_token.token_code,
        FALSE,
        NOW(),
        NOW()
    )
    ON CONFLICT (device_id) DO UPDATE
    SET
        device_model = EXCLUDED.device_model,
        app_version = EXCLUDED.app_version,
        activated_token = EXCLUDED.activated_token,
        last_verified_at = NOW();

    RETURN jsonb_build_object(
        'valid', TRUE,
        'status', 'activated',
        'device_id', v_clean_device,
        'activated_at', NOW(),
        'message', 'Perangkat berhasil diverifikasi permanen.'
    );
END;
$$;

-- 6. RPC Admin (hanya user authenticated): Rotasi atau nonaktifkan token aktif
CREATE OR REPLACE FUNCTION public.admin_set_active_token(
    p_new_token TEXT,
    p_is_active BOOLEAN DEFAULT TRUE,
    p_note TEXT DEFAULT ''
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_clean_token TEXT := UPPER(BTRIM(COALESCE(p_new_token, '')));
    v_result RECORD;
BEGIN
    IF auth.role() <> 'authenticated' THEN
        RAISE EXCEPTION 'Unauthorized: admin login required';
    END IF;

    IF v_clean_token = '' THEN
        RAISE EXCEPTION 'Token tidak boleh kosong';
    END IF;

    IF p_is_active THEN
        UPDATE public.app_activation_tokens
        SET is_active = FALSE,
            updated_at = NOW()
        WHERE is_active = TRUE;
    END IF;

    INSERT INTO public.app_activation_tokens (token_code, is_active, note, updated_at)
    VALUES (v_clean_token, p_is_active, COALESCE(p_note, ''), NOW())
    ON CONFLICT (token_code) DO UPDATE
    SET is_active = EXCLUDED.is_active,
        note = EXCLUDED.note,
        updated_at = NOW()
    RETURNING id, token_code, is_active, note, updated_at INTO v_result;

    RETURN jsonb_build_object(
        'id', v_result.id,
        'token', v_result.token_code,
        'is_active', v_result.is_active,
        'note', v_result.note,
        'updated_at', v_result.updated_at
    );
END;
$$;

-- Hak akses eksekusi RPC
REVOKE ALL ON FUNCTION public.get_active_app_token() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_active_app_token() TO anon, authenticated;

REVOKE ALL ON FUNCTION public.verify_device_activation(TEXT, TEXT, TEXT, TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.verify_device_activation(TEXT, TEXT, TEXT, TEXT) TO anon, authenticated;

REVOKE ALL ON FUNCTION public.admin_set_active_token(TEXT, BOOLEAN, TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.admin_set_active_token(TEXT, BOOLEAN, TEXT) TO authenticated;

-- 7. Data awal token default (sesuai preview VHW4F, bisa langsung diganti dari Panel Admin)
INSERT INTO public.app_activation_tokens (token_code, is_active, note)
VALUES ('VHW4F', TRUE, 'Token verifikasi awal default')
ON CONFLICT (token_code) DO NOTHING;
