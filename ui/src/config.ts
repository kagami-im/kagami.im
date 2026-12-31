/**
 * Single build-time switch for deployments that have a backend.
 * Set `VITE_BACKEND_ENABLED=true` to turn on every backend-dependent feature (articles API,
 * auth session/UI, and any future capability); anything else keeps the site static-only.
 */
export const backendEnabled: boolean = import.meta.env.VITE_BACKEND_ENABLED === 'true'
