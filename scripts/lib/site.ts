export interface SiteValues {
  APK_FILE: string;
  VERSION: string;
  REPO_URL: string;
  REPO_FINGERPRINT: string;
  APK_CERT_SHA256: string;
  DROIDIFY_LINK: string;
}

export function escapeHtml(value: string): string {
  return value
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

export function droidifyLink(repoUrl: string, fingerprint: string): string {
  const url = new URL(repoUrl);
  if (url.protocol !== "https:") throw new Error("repository URL must use https");
  return `fdroidrepos://${url.host}${url.pathname}?fingerprint=${fingerprint.toUpperCase()}`;
}

export function renderTemplate(template: string, values: SiteValues): string {
  const rendered = template.replace(/\{\{([A-Z0-9_]+)\}\}/g, (_match, key: string) => {
    const value = (values as unknown as Record<string, string | undefined>)[key];
    if (value === undefined) throw new Error(`template placeholder has no value: ${key}`);
    return escapeHtml(value);
  });
  if (/\{\{[A-Z0-9_]+\}\}/.test(rendered)) throw new Error("unresolved template placeholder");
  return rendered;
}
