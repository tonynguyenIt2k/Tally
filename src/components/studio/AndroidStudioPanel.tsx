import React, { useMemo, useState } from 'react';
import {
  Check,
  Copy,
  Download,
  FileCode2,
  FlaskConical,
  FolderTree,
  GitBranch,
  Layers,
} from 'lucide-react';
import JSZip from 'jszip';
import {
  ANDROID_PROJECT_FILES,
  ARCHITECTURE_LAYERS,
  SOLID_PRINCIPLES,
  type AndroidSourceFile,
} from '../../data/androidProject';

export type StudioSection = 'FILES' | 'ARCHITECTURE' | 'TESTS' | 'CICD';

const LAYER_FILTERS: Array<'All' | AndroidSourceFile['layer']> = [
  'All',
  'Domain',
  'Data',
  'DI',
  'Presentation',
  'Tests',
  'CI/CD',
  'Gradle',
];

export async function downloadAndroidZip() {
  const zip = new JSZip();
  for (const file of ANDROID_PROJECT_FILES) {
    zip.file(file.path, file.content);
  }
  const blob = await zip.generateAsync({ type: 'blob' });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = 'Tally-Android-Kotlin.zip';
  anchor.click();
  URL.revokeObjectURL(url);
}

interface AndroidStudioPanelProps {
  activeSection: StudioSection;
  onChangeSection: (section: StudioSection) => void;
}

export function AndroidStudioPanel({
  activeSection,
  onChangeSection,
}: AndroidStudioPanelProps) {
  const [layerFilter, setLayerFilter] = useState<'All' | AndroidSourceFile['layer']>('All');
  const [selectedPath, setSelectedPath] = useState<string>(
    'app/src/main/java/com/monii/moneycalendar/domain/usecase/GetMonthlySummaryUseCase.kt'
  );
  const [copiedPath, setCopiedPath] = useState<string | null>(null);
  const [downloading, setDownloading] = useState(false);

  const visibleFiles = useMemo(() => {
    if (activeSection === 'TESTS') {
      return ANDROID_PROJECT_FILES.filter((f) => f.layer === 'Tests');
    }
    if (activeSection === 'CICD') {
      return ANDROID_PROJECT_FILES.filter((f) => f.layer === 'CI/CD');
    }
    if (layerFilter === 'All') return ANDROID_PROJECT_FILES;
    return ANDROID_PROJECT_FILES.filter((f) => f.layer === layerFilter);
  }, [activeSection, layerFilter]);

  const activeFile = useMemo(() => {
    const match = visibleFiles.find((f) => f.path === selectedPath);
    return match || visibleFiles[0] || ANDROID_PROJECT_FILES[0];
  }, [visibleFiles, selectedPath]);

  const handleCopy = async (file: AndroidSourceFile) => {
    try {
      await navigator.clipboard.writeText(file.content);
      setCopiedPath(file.path);
      setTimeout(() => setCopiedPath(null), 1600);
    } catch {
      // Clipboard API fallback ignored if denied
    }
  };

  const handleDownload = async () => {
    setDownloading(true);
    try {
      await downloadAndroidZip();
    } finally {
      setDownloading(false);
    }
  };

  const shortName = (filePath: string) => filePath.split('/').pop() || filePath;

  return (
    <section className="flex flex-col rounded-[28px] bg-white border border-[#E2EAE3] shadow-[0_18px_45px_-28px_rgba(30,52,40,0.22)] overflow-hidden min-h-[600px] lg:h-[790px]">
      {/* Panel Header */}
      <div className="px-5 py-4 border-b border-[#ECF2EC] flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-[18px] font-extrabold tracking-tight text-[#1E3328]">
            Native Android Kotlin Project
          </h2>
          <p className="text-[12.5px] text-[#66796F] mt-0.5">
            Jetpack Compose · Material 3 · MVVM · Clean Architecture · Hilt · Room · Retrofit · MockK
          </p>
        </div>

        <button
          type="button"
          onClick={handleDownload}
          disabled={downloading}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[12.5px] font-bold transition whitespace-nowrap shrink-0 cursor-pointer disabled:opacity-60"
        >
          <Download className="w-4 h-4" />
          <span>{downloading ? 'Preparing ZIP...' : `Download Project (${ANDROID_PROJECT_FILES.length} files)`}</span>
        </button>
      </div>

      {/* Section Tabs */}
      <div className="px-5 pt-3 pb-2 border-b border-[#F0F4F0] flex items-center justify-between gap-3 flex-wrap">
        <div className="inline-flex items-center gap-1 p-1 rounded-xl bg-[#EFF4EF]">
          {([
            ['FILES', 'Source Files', FolderTree],
            ['ARCHITECTURE', 'Architecture & SOLID', Layers],
            ['TESTS', 'MockK Unit Tests', FlaskConical],
            ['CICD', 'Auto Release', GitBranch],
          ] as const).map(([key, label, Icon]) => {
            const active = activeSection === key;
            return (
              <button
                key={key}
                type="button"
                onClick={() => onChangeSection(key)}
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-[12px] font-bold transition whitespace-nowrap cursor-pointer ${
                  active
                    ? 'bg-white text-[#1E382A] shadow-xs'
                    : 'text-[#61746A] hover:text-[#1E382A]'
                }`}
              >
                <Icon className="w-3.5 h-3.5" />
                <span>{label}</span>
              </button>
            );
          })}
        </div>

        {activeSection === 'FILES' && (
          <div className="flex items-center gap-1 overflow-x-auto pb-0.5">
            {LAYER_FILTERS.map((layer) => {
              const active = layerFilter === layer;
              return (
                <button
                  key={layer}
                  type="button"
                  onClick={() => setLayerFilter(layer)}
                  className={`px-2.5 py-1 rounded-lg text-[11.5px] font-semibold transition whitespace-nowrap cursor-pointer ${
                    active
                      ? 'bg-[#D7E6D6] text-[#1D3B2A]'
                      : 'text-[#6C7F75] hover:bg-[#F3F7F3]'
                  }`}
                >
                  {layer}
                </button>
              );
            })}
          </div>
        )}
      </div>

      {/* Body */}
      {activeSection === 'ARCHITECTURE' ? (
        <div className="flex-1 overflow-y-auto soft-scroll p-5 space-y-6">
          <div>
            <h3 className="text-[14px] font-extrabold text-[#1E3328] mb-3">
              Clean Architecture Layer Separation
            </h3>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              {ARCHITECTURE_LAYERS.map((layer) => (
                <div
                  key={layer.name}
                  className="rounded-2xl bg-[#F7FAF7] border border-[#E6EFE6] p-4 space-y-2"
                >
                  <p className="text-[13.5px] font-extrabold text-[#213B2D]">{layer.name}</p>
                  <p className="text-[12px] text-[#5C7065] leading-relaxed">{layer.role}</p>
                  <p className="text-[11.5px] font-mono text-[#385E47] pt-1">
                    {layer.items.join(' · ')}
                  </p>
                </div>
              ))}
            </div>
          </div>

          <div>
            <h3 className="text-[14px] font-extrabold text-[#1E3328] mb-3">
              SOLID Principles Applied
            </h3>
            <div className="divide-y divide-[#ECF2EC] border border-[#E6EFE6] rounded-2xl overflow-hidden">
              {SOLID_PRINCIPLES.map((item) => (
                <div key={item.letter} className="px-4 py-3 bg-white flex items-start gap-3">
                  <span className="w-7 h-7 rounded-lg bg-[#E4F0E4] text-[#224531] font-extrabold text-[13px] flex items-center justify-center shrink-0">
                    {item.letter}
                  </span>
                  <div>
                    <p className="text-[13px] font-bold text-[#1F352A]">{item.title}</p>
                    <p className="text-[12px] text-[#5C7065] mt-0.5 leading-relaxed">{item.detail}</p>
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="rounded-2xl bg-[#19231E] text-[#E6F1E9] p-4 space-y-2">
            <p className="text-[12.5px] font-bold text-[#A5D9B5]">
              How to run in Android Studio
            </p>
            <ol className="text-[12px] text-[#CFE0D4] space-y-1 list-decimal list-inside leading-relaxed">
              <li>Click <strong className="text-white">Download Project</strong> above and unzip <code className="text-[#A5D9B5]">Tally-Android-Kotlin.zip</code>.</li>
              <li>Open the folder in Android Studio Ladybug (2024.2+) and let Gradle sync dependencies from <code className="text-[#A5D9B5]">libs.versions.toml</code>.</li>
              <li>Run the unit test suite with <code className="text-[#A5D9B5]">./gradlew testDebugUnitTest</code>.</li>
            </ol>
          </div>
        </div>
      ) : (
        <div className="flex-1 min-h-0 grid grid-cols-1 md:grid-cols-[248px_1fr]">
          {/* File Tree Column */}
          <aside className="border-b md:border-b-0 md:border-r border-[#ECF2EC] bg-[#FAFCFA] overflow-y-auto soft-scroll p-2.5 space-y-1 max-h-[200px] md:max-h-none">
            {visibleFiles.map((file) => {
              const active = activeFile.path === file.path;
              return (
                <button
                  key={file.path}
                  type="button"
                  onClick={() => setSelectedPath(file.path)}
                  className={`w-full text-left px-2.5 py-2 rounded-xl transition flex items-start gap-2 cursor-pointer ${
                    active
                      ? 'bg-[#DFECDE] text-[#1C3829]'
                      : 'text-[#4B5F55] hover:bg-[#EFF4EF]'
                  }`}
                >
                  <FileCode2 className="w-3.5 h-3.5 mt-0.5 shrink-0 opacity-75" />
                  <div className="min-w-0">
                    <p className="text-[12px] font-bold truncate">{shortName(file.path)}</p>
                    <p className="text-[10.5px] text-[#73867C] truncate">
                      {file.layer}
                    </p>
                  </div>
                </button>
              );
            })}
          </aside>

          {/* Code Viewer Column */}
          <div className="flex flex-col min-w-0 min-h-0 bg-[#141C18] text-[#E6F0E9]">
            <div className="px-4 py-2.5 border-b border-white/10 flex items-center justify-between gap-2 shrink-0">
              <div className="min-w-0">
                <p className="text-[11.5px] font-mono text-[#A6D7B4] truncate">
                  {activeFile.path}
                </p>
                <p className="text-[11px] text-[#98ABA0] truncate mt-0.5">
                  {activeFile.summary}
                </p>
              </div>
              <button
                type="button"
                onClick={() => handleCopy(activeFile)}
                className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-white/10 hover:bg-white/18 text-[11.5px] font-semibold text-white transition shrink-0 cursor-pointer whitespace-nowrap"
              >
                {copiedPath === activeFile.path ? (
                  <>
                    <Check className="w-3.5 h-3.5 text-[#86EFAC]" />
                    <span>Copied</span>
                  </>
                ) : (
                  <>
                    <Copy className="w-3.5 h-3.5" />
                    <span>Copy</span>
                  </>
                )}
              </button>
            </div>

            <pre className="flex-1 overflow-auto soft-scroll p-4 text-[12px] leading-[1.6] font-mono">
              <code>
                {activeFile.content.split('\n').map((line, i) => (
                  <div key={i} className="flex">
                    <span className="w-9 pr-3 text-right select-none text-[#53685D] tabular-nums shrink-0">
                      {i + 1}
                    </span>
                    <span className="whitespace-pre text-[#E3EFE7]">{line || ' '}</span>
                  </div>
                ))}
              </code>
            </pre>
          </div>
        </div>
      )}
    </section>
  );
}
