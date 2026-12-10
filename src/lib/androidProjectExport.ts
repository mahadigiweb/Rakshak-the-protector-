import JSZip from 'jszip';
import buildApkWorkflowRaw from '/android-project/.github/workflows/build-apk.yml?raw';

const rawAndroidFiles = import.meta.glob('/android-project/**/*', {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>;

export interface AndroidProjectFile {
  path: string;
  relativePath: string;
  category: 'Gradle & Build' | 'Manifest & Resources' | 'Kotlin Engines' | 'Compose UI & VM' | 'Database & Security' | 'Unit Tests & Docs';
  content: string;
}

function categorize(rel: string): AndroidProjectFile['category'] {
  if (rel.endsWith('.kts') || rel.endsWith('.toml') || rel.endsWith('.properties') || rel.endsWith('.pro')) {
    return 'Gradle & Build';
  }
  if (rel.includes('/res/') || rel.endsWith('AndroidManifest.xml')) {
    return 'Manifest & Resources';
  }
  if (rel.includes('/test/') || rel.endsWith('README.md')) {
    return 'Unit Tests & Docs';
  }
  if (rel.includes('/ui/') || rel.endsWith('MainActivity.kt') || rel.endsWith('RakshakApplication.kt')) {
    return 'Compose UI & VM';
  }
  if (rel.includes('/data/') || rel.includes('/security/')) {
    return 'Database & Security';
  }
  return 'Kotlin Engines';
}

export function getAndroidProjectFiles(): AndroidProjectFile[] {
  const combined: Record<string, string> = {
    ...rawAndroidFiles,
    '/android-project/.github/workflows/build-apk.yml': buildApkWorkflowRaw,
  };
  return Object.entries(combined)
    .map(([fullPath, content]) => {
      const relativePath = fullPath.replace(/^\/android-project\//, '');
      return {
        path: fullPath,
        relativePath,
        category: categorize(relativePath),
        content,
      };
    })
    .sort((a, b) => a.relativePath.localeCompare(b.relativePath));
}

export async function downloadAndroidProjectZip(): Promise<void> {
  const zip = new JSZip();
  const files = getAndroidProjectFiles();
  for (const file of files) {
    zip.file(`RakshakTheProtector/${file.relativePath}`, file.content);
  }
  const blob = await zip.generateAsync({ type: 'blob' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = 'rakshak-android-studio-project.zip';
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}
