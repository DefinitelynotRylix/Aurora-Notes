import test from 'node:test';
import assert from 'node:assert/strict';
import {
  GITHUB_REPO,
  buildGitHubReleasesApiUrl,
  fetchGitHubReleasesApi,
  isAllowedGitHubApiUrl,
  isAllowedGitHubDownloadUrl,
  resolveActiveAppBuild,
  sanitizeGitHubRepoSlug,
} from './appVersion';

test('resolveActiveAppBuild keeps baked build version when localStorage is empty or stale', () => {
  assert.deepEqual(resolveActiveAppBuild(null, null, '1.4.0', 200), {
    version: '1.4.0',
    buildCode: 200,
  });

  // Stale 1.3.99 cached in localStorage should update to baked 1.4.0 (200)
  assert.deepEqual(resolveActiveAppBuild('1.3.99', 199, '1.4.0', 200), {
    version: '1.4.0',
    buildCode: 200,
  });

  // Stale legacy build code 140 for 1.4.0 updates to 200
  assert.deepEqual(resolveActiveAppBuild('1.4.0', 140, '1.4.0', 200), {
    version: '1.4.0',
    buildCode: 200,
  });
});

test('resolveActiveAppBuild preserves newer GitHub release version pulled after build', () => {
  assert.deepEqual(resolveActiveAppBuild('1.4.5', 205, '1.4.0', 200), {
    version: '1.4.5',
    buildCode: 205,
  });
});

test('sanitizeGitHubRepoSlug rejects malformed or traversing slugs', () => {
  assert.equal(sanitizeGitHubRepoSlug('DefinitelynotRylix/Aurora-Notes'), GITHUB_REPO);
  assert.equal(sanitizeGitHubRepoSlug('https://github.com/octocat/Hello-World/'), 'octocat/Hello-World');
  assert.equal(sanitizeGitHubRepoSlug('../other/repo'), GITHUB_REPO);
  assert.equal(sanitizeGitHubRepoSlug('evil.com/a/b/c'), GITHUB_REPO);
  assert.equal(sanitizeGitHubRepoSlug(''), GITHUB_REPO);
});

test('isAllowedGitHubApiUrl only allows HTTPS api.github.com release endpoints', () => {
  assert.equal(
    isAllowedGitHubApiUrl('https://api.github.com/repos/DefinitelynotRylix/Aurora-Notes/releases?per_page=10'),
    true
  );
  assert.equal(
    isAllowedGitHubApiUrl('https://api.github.com/repos/DefinitelynotRylix/Aurora-Notes/releases/latest'),
    true
  );
  assert.equal(
    buildGitHubReleasesApiUrl(GITHUB_REPO, 'list', 5),
    'https://api.github.com/repos/DefinitelynotRylix/Aurora-Notes/releases?per_page=5'
  );

  // Reject non-GitHub, HTTP, custom ports, credentials, and unrelated API paths
  assert.equal(isAllowedGitHubApiUrl('http://api.github.com/repos/a/b/releases'), false);
  assert.equal(isAllowedGitHubApiUrl('https://example.com/repos/a/b/releases'), false);
  assert.equal(isAllowedGitHubApiUrl('https://api.github.com.evil.com/repos/a/b/releases'), false);
  assert.equal(isAllowedGitHubApiUrl('https://user@api.github.com/repos/a/b/releases'), false);
  assert.equal(isAllowedGitHubApiUrl('https://api.github.com:8443/repos/a/b/releases'), false);
  assert.equal(isAllowedGitHubApiUrl('https://api.github.com/users/octocat'), false);
});

test('isAllowedGitHubDownloadUrl only permits HTTPS GitHub release download hosts', () => {
  assert.equal(
    isAllowedGitHubDownloadUrl('https://github.com/DefinitelynotRylix/Aurora-Notes/releases/download/v1.4.0/app.apk'),
    true
  );
  assert.equal(
    isAllowedGitHubDownloadUrl('https://objects.githubusercontent.com/github-production-release-asset-2e65be/app.apk'),
    true
  );
  assert.equal(
    isAllowedGitHubDownloadUrl('https://release-assets.githubusercontent.com/asset/app.apk'),
    true
  );

  assert.equal(isAllowedGitHubDownloadUrl('http://github.com/DefinitelynotRylix/Aurora-Notes/releases/app.apk'), false);
  assert.equal(isAllowedGitHubDownloadUrl('https://evil.example.com/app.apk'), false);
  assert.equal(isAllowedGitHubDownloadUrl('https://codeload.github.com/a/b/zip/main'), false);
});

test('fetchGitHubReleasesApi blocks non-GitHub URLs before any network request', async () => {
  await assert.rejects(
    () => fetchGitHubReleasesApi('https://example.com/data.json'),
    /Blocked network request outside GitHub update servers/
  );
});
