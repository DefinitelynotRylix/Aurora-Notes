import { compareReleaseVersions, extractReleaseRunNumber } from './editorRules';

declare const __APP_BUILD_VERSION__: string | undefined;
declare const __APP_BUILD_CODE__: number | undefined;

export const DEFAULT_BASE_VERSION = '1.4.0';
export const DEFAULT_BASE_BUILD_CODE = 200;

const envObj: Record<string, string | undefined> =
  typeof import.meta !== 'undefined' && (import.meta as unknown as { env?: Record<string, string | undefined> }).env
    ? ((import.meta as unknown as { env: Record<string, string | undefined> }).env)
    : {};

export const BUILD_VERSION: string =
  typeof __APP_BUILD_VERSION__ !== 'undefined'
    ? __APP_BUILD_VERSION__
    : (envObj.VITE_APP_VERSION || DEFAULT_BASE_VERSION);

export const BUILD_CODE: number =
  typeof __APP_BUILD_CODE__ !== 'undefined'
    ? __APP_BUILD_CODE__
    : (Number(envObj.VITE_APP_BUILD_CODE) || DEFAULT_BASE_BUILD_CODE);

export const STORAGE_INSTALLED_VERSION_KEY = 'aurora-installed-version-v1';
export const STORAGE_INSTALLED_BUILD_CODE_KEY = 'aurora-installed-build-code-v1';
export const VERSION_CHANGE_EVENT = 'aurora-app-version-changed';
export const GITHUB_REPO = 'DefinitelynotRylix/Aurora-Notes';

const GITHUB_REPO_SLUG_REGEX = /^[A-Za-z0-9._-]+\/[A-Za-z0-9._-]+$/;
const ALLOWED_GITHUB_API_HOSTS = new Set(['api.github.com']);
const ALLOWED_GITHUB_DOWNLOAD_HOSTS = new Set([
  'github.com',
  'objects.githubusercontent.com',
  'release-assets.githubusercontent.com',
  'github-releases.githubusercontent.com',
]);

/**
 * Validates a GitHub `owner/repo` slug and falls back to the official Aurora Notes repository.
 */
export function sanitizeGitHubRepoSlug(rawSlug?: string | null): string {
  const cleaned = (rawSlug || '')
    .trim()
    .replace(/^https?:\/\/github\.com\//i, '')
    .replace(/^\/+|\/+$/g, '');
  if (!cleaned || cleaned.includes('..') || !GITHUB_REPO_SLUG_REGEX.test(cleaned)) {
    return GITHUB_REPO;
  }
  return cleaned;
}

/**
 * Returns true ONLY for HTTPS GitHub API release URLs on `api.github.com` with no credentials or custom ports.
 */
export function isAllowedGitHubApiUrl(rawUrl: string): boolean {
  try {
    const parsed = new URL(rawUrl);
    if (parsed.protocol !== 'https:') return false;
    if (parsed.username || parsed.password || parsed.port) return false;
    if (!ALLOWED_GITHUB_API_HOSTS.has(parsed.hostname.toLowerCase())) return false;
    return /^\/repos\/[A-Za-z0-9._-]+\/[A-Za-z0-9._-]+\/releases(?:\/latest)?$/.test(parsed.pathname);
  } catch {
    return false;
  }
}

/**
 * Returns true ONLY for HTTPS GitHub release/APK download URLs hosted on GitHub servers.
 */
export function isAllowedGitHubDownloadUrl(rawUrl: string): boolean {
  try {
    const parsed = new URL(rawUrl);
    if (parsed.protocol !== 'https:') return false;
    if (parsed.username || parsed.password || parsed.port) return false;
    return ALLOWED_GITHUB_DOWNLOAD_HOSTS.has(parsed.hostname.toLowerCase());
  } catch {
    return false;
  }
}

/**
 * Builds a strictly validated GitHub Releases API URL for checking updates.
 */
export function buildGitHubReleasesApiUrl(
  repoSlug: string | null | undefined,
  mode: 'list' | 'latest' = 'list',
  perPage = 10
): string {
  const safeSlug = sanitizeGitHubRepoSlug(repoSlug);
  const clampedPerPage = Math.max(1, Math.min(20, Math.floor(perPage)));
  const url =
    mode === 'latest'
      ? `https://api.github.com/repos/${safeSlug}/releases/latest`
      : `https://api.github.com/repos/${safeSlug}/releases?per_page=${clampedPerPage}`;
  if (!isAllowedGitHubApiUrl(url)) {
    throw new Error('Blocked non-GitHub update endpoint');
  }
  return url;
}

/**
 * Performs an isolated GitHub-only update check request, blocking redirects, cookies, and non-GitHub hosts.
 */
export async function fetchGitHubReleasesApi(url: string): Promise<Response> {
  if (!isAllowedGitHubApiUrl(url)) {
    throw new Error('Blocked network request outside GitHub update servers');
  }
  return fetch(url, {
    method: 'GET',
    headers: { Accept: 'application/vnd.github+json' },
    credentials: 'omit',
    referrerPolicy: 'no-referrer',
    redirect: 'error',
  });
}

function parseStoredBuildCode(raw: string | null): number | null {
  if (!raw) return null;
  const parsed = Number(raw);
  return Number.isFinite(parsed) && parsed > 100 ? parsed : null;
}

/**
 * Resolves the active version/build code, ensuring a newer baked build
 * always supersedes older cached values in localStorage while preserving
 * newer versions pulled from GitHub Releases.
 */
export function resolveActiveAppBuild(
  storedVersion: string | null,
  storedBuildCode: number | null,
  buildVersion: string = BUILD_VERSION,
  buildCode: number = BUILD_CODE
): { version: string; buildCode: number } {
  const cleanStored = storedVersion?.trim();
  if (!cleanStored) {
    return { version: buildVersion, buildCode };
  }

  const effectiveStoredBuild = storedBuildCode && storedBuildCode > 100 ? storedBuildCode : null;
  const buildRunNum = buildCode > 100 ? buildCode - 100 : null;
  const cmp = compareReleaseVersions(buildVersion, cleanStored, buildRunNum, effectiveStoredBuild);

  if (cmp >= 0) {
    return {
      version: buildVersion,
      buildCode: Math.max(buildCode, effectiveStoredBuild ?? buildCode),
    };
  }

  return {
    version: cleanStored,
    buildCode: effectiveStoredBuild ?? buildCode,
  };
}

/**
 * Returns the currently active version of the application.
 * Defaults to the build version, but updates dynamically if a newer
 * version was deployed or pulled from GitHub Releases.
 */
export function getAppVersion(): string {
  if (typeof window === 'undefined') return BUILD_VERSION;
  try {
    const storedVer = localStorage.getItem(STORAGE_INSTALLED_VERSION_KEY);
    const storedCode = parseStoredBuildCode(localStorage.getItem(STORAGE_INSTALLED_BUILD_CODE_KEY));
    return resolveActiveAppBuild(storedVer, storedCode).version;
  } catch {
    return BUILD_VERSION;
  }
}

/**
 * Returns the currently active numeric build code of the application.
 */
export function getAppBuildCode(): number {
  if (typeof window === 'undefined') return BUILD_CODE;
  try {
    const storedVer = localStorage.getItem(STORAGE_INSTALLED_VERSION_KEY);
    const storedCode = parseStoredBuildCode(localStorage.getItem(STORAGE_INSTALLED_BUILD_CODE_KEY));
    return resolveActiveAppBuild(storedVer, storedCode).buildCode;
  } catch {
    return BUILD_CODE;
  }
}

/**
 * Persists the active version and build code in localStorage and notifies listeners.
 */
export function setAppVersion(version: string, buildCode?: number): void {
  if (typeof window === 'undefined') return;
  try {
    localStorage.setItem(STORAGE_INSTALLED_VERSION_KEY, version);
    if (typeof buildCode === 'number' && Number.isFinite(buildCode) && buildCode > 0) {
      localStorage.setItem(STORAGE_INSTALLED_BUILD_CODE_KEY, String(buildCode));
    }
    window.dispatchEvent(
      new CustomEvent(VERSION_CHANGE_EVENT, {
        detail: { version, buildCode: buildCode ?? getAppBuildCode() },
      })
    );
  } catch {
    // ignore storage access errors
  }
}

/**
 * Asynchronously synchronizes the version indicator with the latest build
 * published from GitHub pushes in DefinitelynotRylix/Aurora-Notes.
 */
export async function syncVersionWithGitHubReleases(): Promise<{
  updated: boolean;
  version: string;
  buildCode: number;
}> {
  if (typeof window === 'undefined') {
    return { updated: false, version: BUILD_VERSION, buildCode: BUILD_CODE };
  }

  try {
    const apiUrl = buildGitHubReleasesApiUrl(GITHUB_REPO, 'list', 5);
    const resp = await fetchGitHubReleasesApi(apiUrl);
    if (!resp.ok) {
      return { updated: false, version: getAppVersion(), buildCode: getAppBuildCode() };
    }
    const releases = await resp.json();
    if (!Array.isArray(releases) || releases.length === 0) {
      return { updated: false, version: getAppVersion(), buildCode: getAppBuildCode() };
    }

    const sorted = [...releases].sort((a, b) => {
      const tagA = String(a.tag_name || '').replace(/^[vV]/, '');
      const tagB = String(b.tag_name || '').replace(/^[vV]/, '');
      const runA = extractReleaseRunNumber(a.tag_name || '', a.body || '');
      const runB = extractReleaseRunNumber(b.tag_name || '', b.body || '');
      return compareReleaseVersions(tagB, tagA, runB, runA ? 100 + runA : null);
    });

    const latest = sorted[0];
    const rawTag = String(latest.tag_name || '').trim();
    const rawBody = String(latest.body || '');
    const remoteRunNum = extractReleaseRunNumber(rawTag, rawBody);
    const cleanVer = rawTag.replace(/^[vV]/, '');

    const remoteVer = cleanVer || BUILD_VERSION;
    const remoteBuild = remoteRunNum ? 100 + remoteRunNum : getAppBuildCode();

    const currentVer = getAppVersion();
    const currentBuild = getAppBuildCode();

    const cmp = compareReleaseVersions(remoteVer, currentVer, remoteRunNum, currentBuild);
    if (cmp > 0) {
      setAppVersion(remoteVer, remoteBuild);
      return { updated: true, version: remoteVer, buildCode: remoteBuild };
    }
  } catch {
    // Offline or rate-limited: gracefully retain active version
  }

  return { updated: false, version: getAppVersion(), buildCode: getAppBuildCode() };
}
