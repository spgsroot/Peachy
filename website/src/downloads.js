// Filenames are part of the release contract: GitHub follows the latest stable tag.
export const apk = {
  Peachy: 'https://github.com/spgsroot/Peachy/releases/latest/download/app-release-unsigned-signed.apk',
  Quota: 'https://github.com/spgsroot/Quota/releases/latest/download/Quota.apk',
};

// Quota has no public distribution yet. Check only on request, never on a page view.
// A private/debug-only release must not send visitors to a 404 or a test build.
export async function quotaRelease() {
  const response = await fetch('https://api.github.com/repos/spgsroot/Quota/releases/latest', {
    signal: AbortSignal.timeout(8000),
    credentials: 'omit',
    referrerPolicy: 'no-referrer',
  });
  if (response.status === 404) return null;
  if (!response.ok) throw new Error(`GitHub: ${response.status}`);
  const release = await response.json();
  if (release.draft || release.prerelease) return null;
  const asset = release.assets.find(({ name, size, state }) =>
    name === 'Quota.apk' && state === 'uploaded' && size > 0
  );
  return asset ? apk.Quota : null;
}
