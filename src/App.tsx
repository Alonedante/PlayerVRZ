import { useState } from 'react';
import {
  Check,
  Copy,
  FileCode2,
  FolderOpen,
  Glasses,
  Home,
  Link2,
  Lock,
  Play,
  Settings,
  ShieldCheck,
  SlidersHorizontal,
  Smartphone,
} from 'lucide-react';

type PhoneTab = 'home' | 'sources' | 'headset' | 'settings';

interface HeadsetPreset {
  id: string;
  name: string;
  spacingMm: number;
  screenDistMm: number;
  vertDistMm: number;
  fov: number;
  k1: number;
  k2: number;
  k3: number;
}

const HEADSET_PRESETS: HeadsetPreset[] = [
  { id: 'cardboard_2015', name: 'Cardboard 2015', spacingMm: 64, screenDistMm: 39, vertDistMm: 35, fov: 70, k1: 340, k2: 550, k3: 0 },
  { id: 'cardboard_2014', name: 'Cardboard 2014', spacingMm: 60, screenDistMm: 42, vertDistMm: 35, fov: 60, k1: 441, k2: 156, k3: 0 },
  { id: 'bobovr_z4', name: 'BoboVR Z4 / Z6', spacingMm: 63, screenDistMm: 38, vertDistMm: 36, fov: 92, k1: 260, k2: 140, k3: 0 },
  { id: 'homido', name: 'Homido / VR Box', spacingMm: 62, screenDistMm: 44, vertDistMm: 35, fov: 82, k1: 300, k2: 180, k3: 0 },
];

const SCREEN_SHAPES = ['Plana', '180°', '220°', '270°', '360°', 'EAC', 'Custom'];
const STEREO_MODES = ['2D', 'SBS', 'T/B'];

const PROJECT_FILES = [
  { path: '.github/workflows/build-apk.yml', role: 'Compila app-debug.apk automaticamente com JDK 17, Gradle 8.11.1 e Android SDK 35.' },
  { path: 'android-app/app/src/main/AndroidManifest.xml', role: 'Manifesto limpo sem AdMob, AD_ID, Billing, Firebase nem verificações pairip.' },
  { path: 'android-app/app/src/main/java/io/playervrz/app/data/PlayerVrzModels.kt', role: 'Todos os enums e faixas reais extraídos de resources.zip (prefs_*.xml e arrays.xml).' },
  { path: 'android-app/app/src/main/java/io/playervrz/app/data/PlayerVrzStore.kt', role: 'DataStore local para óptica, tracking, áudio, legendas, servidores e memória por vídeo.' },
  { path: 'android-app/app/src/main/java/io/playervrz/app/vr/VrShaderRenderer.kt', role: 'Shader OpenGL ES com 7 formatos, SBS/TB, Eye Swap, Anáglifo, K1/K2/K3 e aberração cromática.' },
  { path: 'android-app/app/src/main/java/io/playervrz/app/vr/VrPlayerActivity.kt', role: 'Player VR paisagem com giroscópio, predição de pose, suavização, mira e HUD auto-ocultável.' },
  { path: 'android-app/app/src/main/java/io/playervrz/app/player/RegularPlayerActivity.kt', role: 'Player 2D Media3 com Picture-in-Picture (PiP) e troca direta para VR.' },
  { path: 'android-app/app/src/main/java/io/playervrz/app/web/WebPlayerActivity.kt', role: 'Navegador sandbox (DuckDuckGo padrão) com zoom de texto e limpeza ao sair.' },
  { path: 'android-app/app/src/main/java/io/playervrz/app/ui/screens/LibraryScreen.kt', role: 'Biblioteca OLED com cards tintados (Pasta/Rede/Web), Continuar VR e opção Perguntar.' },
  { path: 'android-app/app/src/main/java/io/playervrz/app/ui/screens/SourcesScreen.kt', role: 'Streams, SMB2/3, SFTP, WebDAV, Jellyfin/Plex/DLNA, Watch Party e Downloads offline.' },
  { path: 'android-app/app/src/main/java/io/playervrz/app/ui/screens/HeadsetScreen.kt', role: 'Diagrama óptico ao vivo com K1/K2/K3, FOV por lado, aberração cromática e tela VR.' },
  { path: 'android-app/app/src/main/java/io/playervrz/app/ui/screens/SettingsScreen.kt', role: 'Ajustes com busca em tempo real, prévia de legenda, tracking, mouse e Bloqueio PIN/Biometria.' },
];

const REMOVED_ITEMS = [
  'Anúncios AdMob (APPLICATION_ID, AdActivity, AdService, MobileAdsInitProvider, AdGateActivity)',
  'Travas de licença e verificação Play (com.pairip.application, LicenseActivity, CHECK_LICENSE)',
  'Cobrança e bloqueios Premium (Billing, App Lock pago e limite pago de Downloads)',
  'Telemetria e rastreamento (Firebase Analytics, Crashlytics, Measurement, AD_ID, Attribution)',
  'Processos redundantes de anúncios e navegador duplicado (:relaunch, :notice, :browser)',
];

const IMPROVED_ITEMS = [
  'Visual escuro OLED Material 3 refinado a partir dos tokens reais (#6C8CFF / #B388FF / #1B1E26)',
  'Modo Sessão Privada com transição de tema para violeta e zero gravação de histórico',
  'Compatibilidade ampliada de API 32 (Android 12+) para API 26 (Android 8.0+) com targetSdk 35',
  'Aberração cromática R/G/B, K1/K2/K3, Anáglifo vermelho/ciano e suavização/predição reais em GLSL',
  'App Lock (Biometria + PIN SHA-256 com salt) e Downloads offline 100% desbloqueados',
];

const BUILD_CMD = 'gradle assembleDebug --no-daemon --stacktrace';

export default function App() {
  const [phoneTab, setPhoneTab] = useState<PhoneTab>('headset');
  const [presetId, setPresetId] = useState('cardboard_2015');
  const [spacingMm, setSpacingMm] = useState(64);
  const [vertDistMm, setVertDistMm] = useState(35);
  const [fov, setFov] = useState(70);
  const [k1, setK1] = useState(340);
  const [k2, setK2] = useState(550);
  const [k3, setK3] = useState(0);
  const [chromatic, setChromatic] = useState(0);
  const [privateMode, setPrivateMode] = useState(false);
  const [activeShape, setActiveShape] = useState('180°');
  const [activeStereo, setActiveStereo] = useState('SBS');
  const [copied, setCopied] = useState(false);

  const accent = privateMode ? '#B388FF' : '#6C8CFF';
  const eyeGap = ((spacingMm - 40) / 40) * 28 + 38;
  const cy = 64 + (vertDistMm - 35) * -0.9;
  const cornerR = Math.min(26, Math.max(6, (Math.max(0, k1) / 900) * 28 + (Math.max(0, k2) / 900) * 12));
  const caShift = (chromatic / 60) * 4;

  const applyPreset = (p: HeadsetPreset) => {
    setPresetId(p.id);
    setSpacingMm(p.spacingMm);
    setVertDistMm(p.vertDistMm);
    setFov(p.fov);
    setK1(p.k1);
    setK2(p.k2);
    setK3(p.k3);
  };

  const copyCommand = async () => {
    try {
      await navigator.clipboard.writeText(BUILD_CMD);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      setCopied(false);
    }
  };

  const scrollTo = (id: string) => {
    document.getElementById(id)?.scrollIntoView({ behavior: 'smooth' });
  };

  return (
    <div className="min-h-screen bg-[#0F1218] text-[#ECEFF4]">
      <header className="sticky top-0 z-30 border-b border-[#2A303B] bg-[#0F1218]/90 backdrop-blur-md">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-8 px-6 py-4">
          <a href="#topo" className="whitespace-nowrap shrink-0 text-lg font-bold tracking-tight text-[#ECEFF4]">
            PlayerVRZ
          </a>
          <nav className="hidden md:flex items-center gap-6 text-sm font-medium text-[#9AA3B2]">
            <button type="button" onClick={() => scrollTo('previa')} className="whitespace-nowrap shrink-0 hover:text-[#ECEFF4]">Prévia</button>
            <button type="button" onClick={() => scrollTo('parametros')} className="whitespace-nowrap shrink-0 hover:text-[#ECEFF4]">Parâmetros</button>
            <button type="button" onClick={() => scrollTo('gerar-apk')} className="whitespace-nowrap shrink-0 hover:text-[#ECEFF4]">Gerar APK</button>
            <button type="button" onClick={() => scrollTo('arquivos')} className="whitespace-nowrap shrink-0 hover:text-[#ECEFF4]">Arquivos</button>
          </nav>
          <button
            type="button"
            onClick={() => scrollTo('gerar-apk')}
            className="whitespace-nowrap shrink-0 rounded-lg px-4 py-2 text-xs font-semibold text-[#08122A] transition-opacity hover:opacity-90"
            style={{ backgroundColor: accent }}
          >
            Baixar APK
          </button>
        </div>
      </header>

      <main id="topo" className="mx-auto max-w-6xl px-6 py-12 md:py-16">
        <section id="previa" className="grid items-stretch gap-12 lg:grid-cols-[1.08fr_0.92fr]">
          <div className="flex flex-col justify-center gap-6">
            <p className="text-sm font-medium" style={{ color: accent }}>
              Reconstruído dos dois ZIPs · Kotlin · Compose · Media3 · OpenGL ES
            </p>
            <h1 className="text-4xl font-bold leading-[1.08] tracking-tight text-[#ECEFF4] sm:text-5xl">
              Player VR nativo com os mesmos parâmetros, design superior e zero anúncios
            </h1>
            <p className="max-w-xl text-base leading-relaxed text-[#9AA3B2]">
              Os arquivos <code className="text-[#ECEFF4]">resources.zip</code> (1.088 arquivos) e{' '}
              <code className="text-[#ECEFF4]">sources.zip</code> foram lidos diretamente do seu repositório
              para mapear todas as faixas ópticas, modos de tela, áudio, legendas, tracking, servidores e
              fluxos de uso — agora reescritos do zero em <code className="text-[#ECEFF4]">android-app/</code>{' '}
              sem anúncios, sem telemetria e sem travas de licença.
            </p>

            <div className="flex flex-wrap gap-3 pt-1">
              <button
                type="button"
                onClick={() => scrollTo('gerar-apk')}
                className="whitespace-nowrap rounded-lg px-5 py-2.5 text-sm font-semibold text-[#08122A] transition-opacity hover:opacity-90"
                style={{ backgroundColor: accent }}
              >
                Compilar APK no GitHub Actions
              </button>
              <button
                type="button"
                onClick={() => scrollTo('arquivos')}
                className="whitespace-nowrap rounded-lg border border-[#2A303B] px-5 py-2.5 text-sm font-medium text-[#ECEFF4] hover:border-[#6C8CFF]"
              >
                Ver arquivos Kotlin
              </button>
            </div>

            <div className="grid grid-cols-2 gap-6 border-t border-[#2A303B] pt-6 sm:grid-cols-4">
              <div>
                <p className="font-mono text-2xl font-semibold tabular-nums text-[#ECEFF4]">7</p>
                <p className="text-xs text-[#9AA3B2]">Formas (incl. EAC 360°)</p>
              </div>
              <div>
                <p className="font-mono text-2xl font-semibold tabular-nums text-[#ECEFF4]">K1–K3</p>
                <p className="text-xs text-[#9AA3B2]">Brown-Conrady + CA</p>
              </div>
              <div>
                <p className="font-mono text-2xl font-semibold tabular-nums text-[#73EB8C]">0</p>
                <p className="text-xs text-[#9AA3B2]">Anúncios ou licenças</p>
              </div>
              <div>
                <p className="font-mono text-2xl font-semibold tabular-nums text-[#ECEFF4]">API 26+</p>
                <p className="text-xs text-[#9AA3B2]">Android 8.0 até 15</p>
              </div>
            </div>
          </div>

          {/* Interactive Phone Mockup with Real Palette & Controls */}
          <div className="flex flex-col items-center justify-center">
            <div className="w-full max-w-[368px] rounded-[28px] border border-[#2A303B] bg-[#1B1E26] p-3">
              <div className="overflow-hidden rounded-[20px] border border-[#2A303B] bg-[#0F1218]">
                <div className="flex items-center justify-between border-b border-[#2A303B] px-4 py-3 text-xs">
                  <span className="font-semibold text-[#ECEFF4]">PlayerVRZ</span>
                  <span style={{ color: privateMode ? '#B388FF' : '#9AA3B2' }}>
                    {privateMode ? 'Sessão privada' : `${activeShape} · ${activeStereo}`}
                  </span>
                </div>

                <div className="min-h-[430px] p-4">
                  {phoneTab === 'home' && (
                    <div className="space-y-4">
                      <div>
                        <p className="text-lg font-semibold text-[#ECEFF4]">PlayerVRZ</p>
                        <p className="text-xs text-[#9AA3B2]">
                          {privateMode ? 'Histórico pausado' : 'Sem anúncios · sem travas'}
                        </p>
                      </div>

                      <div className="rounded-xl border border-[#2A303B] bg-[#1B1E26] p-3.5">
                        <p className="text-xs font-medium" style={{ color: accent }}>Continuar assistindo</p>
                        <p className="mt-1 truncate text-sm font-semibold text-[#ECEFF4]">Documentário 360° EAC.mkv</p>
                        <p className="text-xs tabular-nums text-[#9AA3B2]">{activeShape} · {activeStereo} · 08:42</p>
                        <div className="mt-3 flex gap-2">
                          <button
                            type="button"
                            onClick={() => setPhoneTab('headset')}
                            className="flex flex-1 items-center justify-center gap-1.5 rounded-lg py-2 text-xs font-semibold text-[#08122A]"
                            style={{ backgroundColor: accent }}
                          >
                            <Play className="h-3.5 w-3.5" />
                            Retomar VR
                          </button>
                          <button type="button" onClick={() => setPhoneTab('sources')} className="rounded-lg border border-[#2A303B] px-3 py-2 text-xs text-[#ECEFF4]">2D</button>
                        </div>
                      </div>

                      <div className="grid grid-cols-3 gap-2">
                        <button type="button" onClick={() => setPhoneTab('sources')} className="flex flex-col items-center gap-1.5 rounded-xl border border-[#2A303B] bg-[#2E2819] py-3 text-xs text-[#ECEFF4]">
                          <FolderOpen className="h-4 w-4" />
                          Arquivo
                        </button>
                        <button type="button" onClick={() => setPhoneTab('sources')} className="flex flex-col items-center gap-1.5 rounded-xl border border-[#2A303B] bg-[#202B47] py-3 text-xs text-[#ECEFF4]">
                          <Link2 className="h-4 w-4" />
                          Rede
                        </button>
                        <button type="button" onClick={() => setPhoneTab('settings')} className="flex flex-col items-center gap-1.5 rounded-xl border border-[#2A303B] bg-[#173029] py-3 text-xs text-[#ECEFF4]">
                          <Lock className="h-4 w-4" />
                          Lock
                        </button>
                      </div>

                      <div className="space-y-2">
                        <p className="text-xs text-[#9AA3B2]">Formas de tela reais</p>
                        <div className="flex flex-wrap gap-1.5">
                          {SCREEN_SHAPES.map((s) => (
                            <button
                              key={s}
                              type="button"
                              onClick={() => setActiveShape(s)}
                              className={`rounded-md border px-2 py-1 text-[11px] font-medium ${
                                activeShape === s
                                  ? 'border-transparent text-[#08122A]'
                                  : 'border-[#2A303B] bg-[#1B1E26] text-[#9AA3B2]'
                              }`}
                              style={activeShape === s ? { backgroundColor: accent } : undefined}
                            >
                              {s}
                            </button>
                          ))}
                        </div>
                        <div className="flex gap-1.5 pt-1">
                          {STEREO_MODES.map((st) => (
                            <button
                              key={st}
                              type="button"
                              onClick={() => setActiveStereo(st)}
                              className={`rounded-md border px-2.5 py-1 text-[11px] font-medium ${
                                activeStereo === st
                                  ? 'border-transparent bg-[#B388FF] text-[#1A0F33]'
                                  : 'border-[#2A303B] bg-[#1B1E26] text-[#9AA3B2]'
                              }`}
                            >
                              {st}
                            </button>
                          ))}
                        </div>
                      </div>
                    </div>
                  )}

                  {phoneTab === 'sources' && (
                    <div className="space-y-3.5">
                      <div>
                        <p className="text-lg font-semibold text-[#ECEFF4]">Fontes e Rede</p>
                        <p className="text-xs text-[#9AA3B2]">SMB2/3 · SFTP · WebDAV · Jellyfin · Plex · DLNA</p>
                      </div>
                      <div className="rounded-xl border border-[#2A303B] bg-[#202B47] p-3.5 text-xs">
                        <p className="font-semibold text-[#ECEFF4]">Servidores e NAS</p>
                        <p className="mt-1 text-[#BDCBE8]">Salve endereços HTTP/WebDAV, SFTP, SMB2/3 ou DLNA direto na biblioteca local.</p>
                      </div>
                      <div className="rounded-xl border border-[#2A303B] bg-[#1B1E26] p-3.5 text-xs">
                        <p className="font-semibold text-[#ECEFF4]">Downloads Offline Liberados</p>
                        <p className="mt-1 text-[#9AA3B2]">Sem trava premium — integrado ao DownloadManager nativo com limite configurável (Ilimitado a 100 GB).</p>
                      </div>
                      <div className="rounded-xl border border-[#2A303B] bg-[#2C2441] p-3.5 text-xs">
                        <p className="font-semibold text-[#ECEFF4]">Assistir junto (Watch Party)</p>
                        <p className="mt-1 font-mono text-[#DCE4FF]">Sala: VRZ-4821</p>
                      </div>
                    </div>
                  )}

                  {phoneTab === 'headset' && (
                    <div className="space-y-3">
                      <div>
                        <p className="text-lg font-semibold text-[#ECEFF4]">Óculos e Óptica</p>
                        <p className="text-xs text-[#9AA3B2]">Prévia real de K1/K2/K3 e aberração cromática</p>
                      </div>

                      <div className="rounded-xl border border-[#2A303B] bg-[#1B1E26] p-2">
                        <svg viewBox="0 0 280 128" className="h-28 w-full" role="img" aria-label="Diagrama óptico VR">
                          <line x1="140" y1="6" x2="140" y2="122" stroke="#303746" strokeWidth="1.5" />
                          {chromatic !== 0 && (
                            <>
                              <rect x={140 - eyeGap - 34 - caShift} y={cy - 36} width={68} height={72} rx={cornerR} fill="none" stroke="rgba(255,90,90,0.4)" strokeWidth="1.5" />
                              <rect x={140 - eyeGap - 34 + caShift} y={cy - 36} width={68} height={72} rx={cornerR} fill="none" stroke="rgba(90,170,255,0.4)" strokeWidth="1.5" />
                              <rect x={140 + eyeGap - 34 - caShift} y={cy - 36} width={68} height={72} rx={cornerR} fill="none" stroke="rgba(255,90,90,0.4)" strokeWidth="1.5" />
                              <rect x={140 + eyeGap - 34 + caShift} y={cy - 36} width={68} height={72} rx={cornerR} fill="none" stroke="rgba(90,170,255,0.4)" strokeWidth="1.5" />
                            </>
                          )}
                          <rect x={140 - eyeGap - 34} y={cy - 36} width={68} height={72} rx={cornerR} fill="rgba(108,140,255,0.08)" stroke="#6C8CFF" strokeWidth="2" />
                          <rect x={140 + eyeGap - 34} y={cy - 36} width={68} height={72} rx={cornerR} fill="rgba(179,136,255,0.08)" stroke="#B388FF" strokeWidth="2" />
                          <circle cx={140 - eyeGap} cy={cy} r="3" fill="#6C8CFF" />
                          <circle cx={140 + eyeGap} cy={cy} r="3" fill="#B388FF" />
                        </svg>
                      </div>

                      <div className="grid grid-cols-2 gap-1.5">
                        {HEADSET_PRESETS.map((p) => (
                          <button
                            key={p.id}
                            type="button"
                            onClick={() => applyPreset(p)}
                            className={`rounded-lg border px-2 py-1.5 text-[11px] font-medium whitespace-nowrap ${
                              presetId === p.id
                                ? 'border-transparent text-[#08122A]'
                                : 'border-[#2A303B] bg-[#1B1E26] text-[#9AA3B2]'
                            }`}
                            style={presetId === p.id ? { backgroundColor: accent } : undefined}
                          >
                            {p.name}
                          </button>
                        ))}
                      </div>

                      <div className="space-y-2 rounded-xl border border-[#2A303B] bg-[#1B1E26] p-3 text-xs">
                        <label className="block">
                          <div className="flex justify-between">
                            <span className="text-[#9AA3B2]">IPD (40–80 mm)</span>
                            <span className="font-mono tabular-nums" style={{ color: accent }}>{spacingMm} mm</span>
                          </div>
                          <input type="range" min={40} max={80} value={spacingMm} onChange={(e) => { setPresetId('custom'); setSpacingMm(Number(e.target.value)); }} className="w-full accent-[#6C8CFF]" />
                        </label>
                        <div className="grid grid-cols-2 gap-3">
                          <label className="block">
                            <div className="flex justify-between">
                              <span className="text-[#9AA3B2]">K1</span>
                              <span className="font-mono tabular-nums" style={{ color: accent }}>{k1}</span>
                            </div>
                            <input type="range" min={-900} max={900} step={10} value={k1} onChange={(e) => { setPresetId('custom'); setK1(Number(e.target.value)); }} className="w-full accent-[#6C8CFF]" />
                          </label>
                          <label className="block">
                            <div className="flex justify-between">
                              <span className="text-[#9AA3B2]">K2</span>
                              <span className="font-mono tabular-nums" style={{ color: accent }}>{k2}</span>
                            </div>
                            <input type="range" min={-900} max={900} step={10} value={k2} onChange={(e) => { setPresetId('custom'); setK2(Number(e.target.value)); }} className="w-full accent-[#6C8CFF]" />
                          </label>
                        </div>
                        <div className="grid grid-cols-2 gap-3">
                          <label className="block">
                            <div className="flex justify-between">
                              <span className="text-[#9AA3B2]">K3</span>
                              <span className="font-mono tabular-nums" style={{ color: accent }}>{k3}</span>
                            </div>
                            <input type="range" min={-300} max={300} step={10} value={k3} onChange={(e) => { setPresetId('custom'); setK3(Number(e.target.value)); }} className="w-full accent-[#6C8CFF]" />
                          </label>
                          <label className="block">
                            <div className="flex justify-between">
                              <span className="text-[#9AA3B2]">Cromática</span>
                              <span className="font-mono tabular-nums" style={{ color: accent }}>{chromatic}</span>
                            </div>
                            <input type="range" min={-60} max={60} step={2} value={chromatic} onChange={(e) => setChromatic(Number(e.target.value))} className="w-full accent-[#6C8CFF]" />
                          </label>
                        </div>
                        <div className="flex justify-between text-[11px] text-[#9AA3B2]">
                          <span>FOV: {fov}°</span>
                          <span>Vert: {vertDistMm} mm</span>
                        </div>
                      </div>
                    </div>
                  )}

                  {phoneTab === 'settings' && (
                    <div className="space-y-3.5">
                      <div>
                        <p className="text-lg font-semibold text-[#ECEFF4]">Ajustes</p>
                        <p className="text-xs text-[#9AA3B2]">Busca em tempo real e privacidade total</p>
                      </div>
                      <div className="rounded-xl border border-[#2A303B] bg-[#1B1E26] p-3.5 text-xs">
                        <div className="flex items-center gap-2 font-semibold text-[#73EB8C]">
                          <ShieldCheck className="h-4 w-4" />
                          Zero anúncios · Zero travas
                        </div>
                        <p className="mt-1.5 text-[#9AA3B2]">App Lock e Downloads Offline estão liberados para uso livre.</p>
                      </div>
                      <button
                        type="button"
                        onClick={() => setPrivateMode((p) => !p)}
                        className="flex w-full items-center justify-between rounded-xl border border-[#2A303B] bg-[#1B1E26] p-3.5 text-xs"
                      >
                        <span className="text-[#ECEFF4]">Sessão privada (tema violeta)</span>
                        <span style={{ color: accent }}>{privateMode ? 'Ligada' : 'Desligada'}</span>
                      </button>
                      <div className="rounded-xl border border-[#2A303B] bg-[#1B1E26] p-3.5 text-xs text-[#9AA3B2]">
                        Áudio (-12/+12 dB · delay ±2000 ms) · Legendas (tamanho 50–300%, cor, negrito, fundo, contorno, altura) · Mouse & Gamepad · Tracking (predição 0–60 ms, suavização 0–100%).
                      </div>
                    </div>
                  )}
                </div>

                <div className="grid grid-cols-4 border-t border-[#2A303B] bg-[#1B1E26] px-1 py-2">
                  {[
                    { id: 'home' as PhoneTab, label: 'Início', icon: Home },
                    { id: 'sources' as PhoneTab, label: 'Fontes', icon: Link2 },
                    { id: 'headset' as PhoneTab, label: 'Óculos', icon: Glasses },
                    { id: 'settings' as PhoneTab, label: 'Ajustes', icon: Settings },
                  ].map((item) => {
                    const Icon = item.icon;
                    const active = phoneTab === item.id;
                    return (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => setPhoneTab(item.id)}
                        className="flex flex-col items-center gap-1 py-1 text-[11px] font-medium"
                        style={{ color: active ? accent : '#9AA3B2' }}
                      >
                        <Icon className="h-4 w-4" />
                        {item.label}
                      </button>
                    );
                  })}
                </div>
              </div>
            </div>
          </div>
        </section>

        <section id="parametros" className="mt-20 border-t border-[#2A303B] pt-14">
          <h2 className="text-2xl font-bold tracking-tight text-[#ECEFF4] sm:text-3xl">
            Removido vs. Melhorado (com base nos dois ZIPs)
          </h2>
          <div className="mt-8 grid gap-6 md:grid-cols-2">
            <div className="rounded-2xl border border-[#2A303B] bg-[#1B1E26] p-6">
              <div className="flex items-center gap-2 text-sm font-semibold text-[#FF8A9B]">
                <ShieldCheck className="h-4 w-4" />
                Removido totalmente
              </div>
              <ul className="mt-4 space-y-3 text-sm text-[#ECEFF4]/90">
                {REMOVED_ITEMS.map((item) => (
                  <li key={item} className="border-b border-[#2A303B] pb-3 last:border-b-0 last:pb-0">{item}</li>
                ))}
              </ul>
            </div>
            <div className="rounded-2xl border border-[#2A303B] bg-[#1B1E26] p-6">
              <div className="flex items-center gap-2 text-sm font-semibold" style={{ color: accent }}>
                <SlidersHorizontal className="h-4 w-4" />
                Melhorias aplicadas
              </div>
              <ul className="mt-4 space-y-3 text-sm text-[#ECEFF4]/90">
                {IMPROVED_ITEMS.map((item) => (
                  <li key={item} className="border-b border-[#2A303B] pb-3 last:border-b-0 last:pb-0">{item}</li>
                ))}
              </ul>
            </div>
          </div>
        </section>

        <section id="gerar-apk" className="mt-20 border-t border-[#2A303B] pt-14">
          <h2 className="text-2xl font-bold tracking-tight text-[#ECEFF4] sm:text-3xl">
            Como gerar seu APK pronto pelo GitHub Actions
          </h2>
          <div className="mt-8 grid gap-6 md:grid-cols-3">
            <div className="rounded-2xl border border-[#2A303B] bg-[#1B1E26] p-6">
              <p className="font-mono text-xs" style={{ color: accent }}>01</p>
              <h3 className="mt-2 text-base font-semibold text-[#ECEFF4]">Sincronize o repositório</h3>
              <p className="mt-2 text-sm text-[#9AA3B2]">Envie este projeto para <code className="text-[#ECEFF4]">Alonedante/PlayerVRZ</code> — a pasta <code className="text-[#ECEFF4]">android-app/</code> e o workflow vão juntos.</p>
            </div>
            <div className="rounded-2xl border border-[#2A303B] bg-[#1B1E26] p-6">
              <p className="font-mono text-xs" style={{ color: accent }}>02</p>
              <h3 className="mt-2 text-base font-semibold text-[#ECEFF4]">Compile na aba Actions</h3>
              <p className="mt-2 text-sm text-[#9AA3B2]">Abra <strong>Actions → Build PlayerVRZ APK → Run workflow</strong> (também roda sozinho a cada push em <code className="text-[#ECEFF4]">android-app/</code>).</p>
            </div>
            <div className="rounded-2xl border border-[#2A303B] bg-[#1B1E26] p-6">
              <p className="font-mono text-xs" style={{ color: accent }}>03</p>
              <h3 className="mt-2 text-base font-semibold text-[#ECEFF4]">Instale e volte para Private</h3>
              <p className="mt-2 text-sm text-[#9AA3B2]">Baixe <code className="text-[#ECEFF4]">PlayerVRZ-debug-apk</code>, instale no Android e já pode voltar o repo para <strong>Private</strong>.</p>
            </div>
          </div>

          <div className="mt-6 flex flex-wrap items-center justify-between gap-4 rounded-xl border border-[#2A303B] bg-[#1B1E26] px-5 py-4">
            <code className="truncate text-sm text-[#ECEFF4]">{BUILD_CMD}</code>
            <button
              type="button"
              onClick={copyCommand}
              className="flex shrink-0 items-center gap-2 rounded-lg border border-[#2A303B] px-3.5 py-2 text-xs font-medium text-[#ECEFF4] hover:border-[#6C8CFF]"
            >
              {copied ? <><Check className="h-3.5 w-3.5 text-[#73EB8C]" /> Copiado</> : <><Copy className="h-3.5 w-3.5" /> Copiar comando</>}
            </button>
          </div>
        </section>

        <section id="arquivos" className="mt-20 border-t border-[#2A303B] pt-14">
          <div className="flex items-end justify-between gap-6">
            <div>
              <h2 className="text-2xl font-bold tracking-tight text-[#ECEFF4] sm:text-3xl">Arquivos nativos criados</h2>
              <p className="mt-2 text-sm text-[#9AA3B2]">Estrutura Kotlin original em <code className="text-[#ECEFF4]">android-app/</code>.</p>
            </div>
            <Smartphone className="hidden h-6 w-6 shrink-0 text-[#9AA3B2] sm:block" />
          </div>

          <div className="mt-8 overflow-hidden rounded-2xl border border-[#2A303B] bg-[#1B1E26]">
            {PROJECT_FILES.map((file, idx) => (
              <div key={file.path} className={`flex flex-col gap-1 px-5 py-4 sm:flex-row sm:items-center sm:justify-between sm:gap-6 ${idx > 0 ? 'border-t border-[#2A303B]' : ''}`}>
                <div className="flex min-w-0 items-center gap-2.5">
                  <FileCode2 className="h-4 w-4 shrink-0" style={{ color: accent }} />
                  <code className="truncate text-xs text-[#ECEFF4] sm:text-sm">{file.path}</code>
                </div>
                <p className="text-xs text-[#9AA3B2] sm:max-w-md sm:text-right">{file.role}</p>
              </div>
            ))}
          </div>
        </section>
      </main>

      <footer className="mt-16 border-t border-[#2A303B] px-6 py-8">
        <div className="mx-auto flex max-w-6xl flex-col items-start justify-between gap-2 text-xs text-[#9AA3B2] sm:flex-row sm:items-center">
          <span className="font-semibold text-[#ECEFF4]">PlayerVRZ</span>
          <span>Base Android nativa limpa · Kotlin + Jetpack Compose + Media3 + OpenGL ES</span>
        </div>
      </footer>
    </div>
  );
}
