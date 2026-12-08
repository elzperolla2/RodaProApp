import { useEffect, useState } from 'react';
import { formatAppVersion as formatAppVersionShared } from '../../shared/rodapro';

export type LatestRelease = {
  version: number;
  /** Nome de exibição (ex.: "2.9.20"). Vem do changelog; opcional em APIs antigas. */
  versionName?: string;
  fileName: string;
  sizeBytes: number;
  sha256: string;
  changelog: string;
  downloadUrl: string;
  publishedAt: string;
};

/** Mantém compatibilidade: delega ao domínio compartilhado (fonte única). */
export function formatAppVersion(version: number, versionName?: string | null): string {
  return formatAppVersionShared(version, versionName);
}

/**
 * Link de download do APK. A URL do arquivo e sempre a mesma, entao o ?v=
 * muda a cada release e impede o navegador de entregar um APK antigo do cache.
 */
export function apkDownloadHref(release: LatestRelease | null): string {
  return release ? `/api/v1/app/latest.apk?v=${release.version}` : '/api/v1/app/latest.apk';
}

export function useLatestRelease(): LatestRelease | null {
  const [release, setRelease] = useState<LatestRelease | null>(null);

  useEffect(() => {
    let alive = true;
    fetch('/api/v1/app/latest', { headers: { Accept: 'application/json' } })
      .then((res) => (res.ok ? res.json() : null))
      .then((data) => {
        if (alive && data && typeof data.version === 'number') {
          setRelease(data as LatestRelease);
        }
      })
      .catch(() => {
        // Sem release publicada o link continua funcionando no modo padrao.
      });
    return () => {
      alive = false;
    };
  }, []);

  return release;
}
