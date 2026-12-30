import fs from 'node:fs';
import path from 'node:path';

/**
 * Generates android-update-manifest.json for Firebase Hosting so the native Android app
 * can check for new GIGAPOWERBMS releases without hitting the unauthenticated GitHub REST API
 * (60 req/hr per IP), while keeping GitHub Releases as the official APK download source.
 *
 * Usage:
 *   Mode A (explicit release metadata from android-release.yml via env vars):
 *     MANIFEST_OUT=release-out/android-update-manifest.json
 *     RELEASE_VERSION_CODE=5
 *     RELEASE_VERSION_NAME=1.1.1
 *     RELEASE_TAG=v1.1.1+5
 *     RELEASE_TITLE="GIGAPOWERBMS v1.1.1 (Build 5)"
 *     RELEASE_NOTES="..."
 *     RELEASE_PUBLISHED_AT=2026-12-30T15:00:00Z
 *     RELEASE_APK_SIZE_BYTES=7239410
 *     RELEASE_APK_SHA256=<64-hex>
 *     RELEASE_CERT_SHA256=<64-hex>
 *     RELEASE_CERT_SHA1=<40-hex>
 *     node scripts/generate-android-update-manifest.mjs
 *
 *   Mode B (web-deploy.yml CI sync using GITHUB_TOKEN):
 *     MANIFEST_OUT=dist/android-update-manifest.json
 *     node scripts/generate-android-update-manifest.mjs --fetch-latest
 */

const REPO_SLUG = 'sameernasir36859-wq/GIGAPOWERBMS';
const PACKAGE_NAME = 'com.solarwatch.bmspro';
const OFFICIAL_APK_NAME = 'GIGAPOWERBMS.apk';
const CHECKSUMS_NAME = 'SHA256SUMS.txt';
const SIDECAR_NAME = 'GIGAPOWERBMS.apk.sha256';
const DEFAULT_CERT_SHA256 = 'a904c821c7e980d4c2e0830d6cd63e7db0ae40b4bd453da1b1d623ce30864f28';
const DEFAULT_CERT_SHA1 = '31257d8ed389eba809ee6cdca99f4cdc18d063d8';

function normalizeHex(raw) {
  return String(raw || '').replace(/[:\s]/g, '').toLowerCase();
}

function isOfficialDownloadUrl(url) {
  try {
    const parsed = new URL(url);
    return (
      parsed.protocol === 'https:' &&
      parsed.hostname.toLowerCase() === 'github.com' &&
      parsed.pathname.toLowerCase().startsWith(`/${REPO_SLUG.toLowerCase()}/releases/download/`)
    );
  } catch {
    return false;
  }
}

function validateAndWriteManifest(manifest, outPath) {
  if (!Number.isInteger(manifest.versionCode) || manifest.versionCode <= 0) {
    throw new Error(`Invalid versionCode: ${manifest.versionCode}`);
  }
  if (!/^[0-9a-f]{64}$/.test(manifest.sha256)) {
    throw new Error(`Invalid 64-hex APK SHA-256: ${manifest.sha256}`);
  }
  if (!isOfficialDownloadUrl(manifest.apkDownloadUrl)) {
    throw new Error(`Refusing untrusted apkDownloadUrl: ${manifest.apkDownloadUrl}`);
  }
  if (manifest.checksumsUrl && !isOfficialDownloadUrl(manifest.checksumsUrl)) {
    throw new Error(`Refusing untrusted checksumsUrl: ${manifest.checksumsUrl}`);
  }
  if (manifest.sidecarSha256Url && !isOfficialDownloadUrl(manifest.sidecarSha256Url)) {
    throw new Error(`Refusing untrusted sidecarSha256Url: ${manifest.sidecarSha256Url}`);
  }
  fs.mkdirSync(path.dirname(outPath), { recursive: true });
  fs.writeFileSync(outPath, `${JSON.stringify(manifest, null, 2)}\n`, 'utf8');
  console.log(
    `Generated ${outPath} (version=${manifest.versionName}, code=${manifest.versionCode}, sha256=${manifest.sha256.slice(0, 12)}...)`
  );
}

function buildFromEnv() {
  const versionCode = Number(process.env.RELEASE_VERSION_CODE || '0');
  const versionName = String(process.env.RELEASE_VERSION_NAME || '').trim();
  const tagName = String(process.env.RELEASE_TAG || '').trim();
  const sha256 = normalizeHex(process.env.RELEASE_APK_SHA256);
  const certSha256 = normalizeHex(process.env.RELEASE_CERT_SHA256 || DEFAULT_CERT_SHA256);
  const certSha1 = normalizeHex(process.env.RELEASE_CERT_SHA1 || DEFAULT_CERT_SHA1);
  const apkSizeBytes = Number(process.env.RELEASE_APK_SIZE_BYTES || '-1');
  const encodedTag = encodeURIComponent(tagName);
  const baseDownload = `https://github.com/${REPO_SLUG}/releases/download/${encodedTag}`;

  return {
    schemaVersion: 1,
    packageName: PACKAGE_NAME,
    versionCode,
    versionName: versionName || tagName.replace(/^v/, '').split('+')[0],
    tagName,
    releaseTitle: String(process.env.RELEASE_TITLE || `GIGAPOWERBMS v${versionName} (Build ${versionCode})`).trim(),
    releaseNotes: String(process.env.RELEASE_NOTES || '').trim(),
    publishedAtIso: String(process.env.RELEASE_PUBLISHED_AT || new Date().toISOString()).trim(),
    apkDownloadUrl: `${baseDownload}/${OFFICIAL_APK_NAME}`,
    apkSizeBytes: Number.isFinite(apkSizeBytes) && apkSizeBytes > 0 ? apkSizeBytes : -1,
    sha256,
    checksumsUrl: `${baseDownload}/${CHECKSUMS_NAME}`,
    sidecarSha256Url: `${baseDownload}/${SIDECAR_NAME}`,
    certSha256,
    certSha1,
    sourceRepo: REPO_SLUG,
    generatedAtIso: new Date().toISOString(),
  };
}

async function fetchLatestFromGitHub() {
  const headers = {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'GIGAPOWERBMS-Manifest-Generator/1.0',
  };
  if (process.env.GITHUB_TOKEN) {
    headers.Authorization = `Bearer ${process.env.GITHUB_TOKEN}`;
  }
  const resp = await fetch(`https://api.github.com/repos/${REPO_SLUG}/releases/latest`, { headers });
  if (!resp.ok) {
    throw new Error(`GitHub releases/latest returned HTTP ${resp.status}`);
  }
  const release = await resp.json();
  if (release.draft || release.prerelease) {
    throw new Error('Latest GitHub release is a draft or prerelease.');
  }

  const assets = Array.isArray(release.assets) ? release.assets : [];
  const apkAsset = assets.find((a) => String(a.name || '').toLowerCase() === OFFICIAL_APK_NAME.toLowerCase());
  const sumsAsset = assets.find((a) => String(a.name || '').toLowerCase() === CHECKSUMS_NAME.toLowerCase());
  const sidecarAsset = assets.find((a) => String(a.name || '').toLowerCase() === SIDECAR_NAME.toLowerCase());
  if (!apkAsset || !apkAsset.browser_download_url) {
    throw new Error(`Latest release missing ${OFFICIAL_APK_NAME} asset.`);
  }

  const tagName = String(release.tag_name || '').trim();
  const body = String(release.body || '').trim();
  const codeFromBody = body.match(/versionCode\s*=\s*(\d+)/)?.[1];
  const codeFromTag = tagName.match(/\+(\d+)$/)?.[1];
  const versionCode = Number(codeFromBody || codeFromTag || '0');
  if (!Number.isInteger(versionCode) || versionCode <= 0) {
    throw new Error(`Unable to determine numeric versionCode for tag '${tagName}'.`);
  }

  // Prefer published SHA256SUMS.txt / sidecar, fallback to body sha256=.
  let sha256 = '';
  for (const checksumAsset of [sumsAsset, sidecarAsset]) {
    if (!checksumAsset?.browser_download_url) continue;
    try {
      const cResp = await fetch(checksumAsset.browser_download_url, { headers: { 'User-Agent': headers['User-Agent'] } });
      if (cResp.ok) {
        const txt = await cResp.text();
        const lines = txt.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
        const matchingLine = lines.find((l) => l.toLowerCase().includes(OFFICIAL_APK_NAME.toLowerCase()));
        const lineMatch = matchingLine?.match(/\b([a-fA-F0-9]{64})\b/);
        const bareMatch = lines.length === 1 && /^[a-fA-F0-9]{64}$/.test(lines[0]) ? [lines[0], lines[0]] : null;
        const match = lineMatch || bareMatch;
        if (match) {
          sha256 = match[1].toLowerCase();
          break;
        }
      }
    } catch {
      // Try next source
    }
  }
  if (!sha256) {
    sha256 = normalizeHex(body.match(/SHA-?256[`*\s:=]+([a-fA-F0-9]{64})\b/i)?.[1] || '');
  }

  return {
    schemaVersion: 1,
    packageName: PACKAGE_NAME,
    versionCode,
    versionName: tagName.replace(/^v/, '').split('+')[0].trim() || String(release.name || 'Unknown'),
    tagName,
    releaseTitle: String(release.name || tagName).trim(),
    releaseNotes: body,
    publishedAtIso: String(release.published_at || '').trim(),
    apkDownloadUrl: apkAsset.browser_download_url,
    apkSizeBytes: typeof apkAsset.size === 'number' ? apkAsset.size : -1,
    sha256,
    checksumsUrl: sumsAsset?.browser_download_url || null,
    sidecarSha256Url: sidecarAsset?.browser_download_url || null,
    certSha256: DEFAULT_CERT_SHA256,
    certSha1: DEFAULT_CERT_SHA1,
    sourceRepo: REPO_SLUG,
    generatedAtIso: new Date().toISOString(),
  };
}

const outPath = path.resolve(process.cwd(), process.env.MANIFEST_OUT || 'dist/android-update-manifest.json');
const fetchLatest = process.argv.includes('--fetch-latest');

if (fetchLatest) {
  try {
    const manifest = await fetchLatestFromGitHub();
    validateAndWriteManifest(manifest, outPath);
  } catch (err) {
    console.warn(`WARN: Skipping android-update-manifest.json generation (${err?.message || err}).`);
    if (process.env.STRICT_ANDROID_MANIFEST === 'true') {
      process.exit(1);
    }
  }
} else {
  const manifest = buildFromEnv();
  validateAndWriteManifest(manifest, outPath);
}
