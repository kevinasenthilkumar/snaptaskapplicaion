/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_APP_NAME?: string
  readonly VITE_BACKEND_URL?: string
  readonly VITE_API_BASE_URL?: string
  readonly VITE_USE_DEV_PROXY?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
