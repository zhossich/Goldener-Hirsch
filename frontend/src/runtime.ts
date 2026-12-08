declare global {
  interface Window { folioEmbeddedAssets?: Record<string,string>; }
}
export const portable = Boolean(window.folioEmbeddedAssets);
export const asset = (path: string) => window.folioEmbeddedAssets?.[path] || path;
export let diningFetch: typeof fetch = (...args) => fetch(...args);
export function installDiningTransport(transport: typeof fetch) { diningFetch = transport; }
