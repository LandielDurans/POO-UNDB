"use client";

/*
  Hero "cidade no papel" (baseado no componente GoRide, adaptado ao FuelFinder).
  A página é um mapa de São Luís desenhado como papel, com carros andando nas ruas,
  e o celular é uma janela para ele: a tela mostra a rua embaixo dele, maior e nas
  cores do app. Toque no mapa para escolher um posto e segure o botão para ir até lá.

  Diferenças do original:
  - Tailwind 3 (sem a sintaxe fill-(--x) do v4) e cn de @/lib/utils.
  - Textos em português, preço por litro em reais, bairros de São Luís.
  - Sem motorista vindo buscar: o seu carro sai do pin e dirige até o posto.
  - A intro (splash) também aparece no celular, que é onde o app é mais usado.
*/

import {
  createContext,
  type KeyboardEvent as ReactKeyboardEvent,
  type MouseEvent as ReactMouseEvent,
  type PointerEvent as ReactPointerEvent,
  type ReactNode,
  type Ref,
  type RefObject,
  type SVGProps,
  useCallback,
  useContext,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import {
  AnimatePresence,
  LazyMotion,
  MotionConfig,
  animate,
  domMax,
  m,
  type MotionValue,
  useMotionValue,
  useTransform,
} from "motion/react";
import {
  ArrowUpRight,
  BatteryFull,
  Check,
  Fuel,
  LoaderCircle,
  MapPin,
  Menu,
  Navigation,
  Share2,
  Signal,
  Star,
  Volume2,
  Wifi,
  X,
} from "lucide-react";
import { LogoMark, Wordmark } from "@/components/logo-mark";
import { cn } from "@/lib/utils";

// ---------- config ----------

// Cores do FuelFinder (as mesmas de globals.css), escritas nas variáveis --gr-*.
const THEME = {
  page: "oklch(0.975 0.012 95)",
  panel: "oklch(0.968 0.014 95)",
  card: "oklch(0.995 0.004 95)",
  ink: "oklch(0.24 0.03 165)",
  grey: "oklch(0.47 0.025 165)",
  line: "oklch(0.24 0.03 165 / 0.09)",
  // O amarelo do "Finder": segunda linha do título, pin, rota e carros
  accent: "oklch(0.84 0.17 88)",
  accentSoft: "oklch(0.95 0.06 95)",
  brand: "oklch(0.5 0.1 165)",
  mapBlock: "oklch(0.935 0.016 95)",
  mapRoad: "#ffffff",
  mapPark: "oklch(0.89 0.06 145)",
  mapWater: "oklch(0.85 0.05 225)",
  paperBlock: "oklch(0.93 0.02 90)",
  paperWater: "oklch(0.91 0.025 220)",
  paperPark: "oklch(0.91 0.035 140)",
};

export interface CityHeroLink {
  label: string;
  href: string;
}

export interface CityHeroCta extends CityHeroLink {
  /** Texto que sobe no lugar do label quando passa o mouse. */
  hover: string;
}

export interface CityHeroProps {
  className?: string;
  nav: { links: CityHeroLink[]; signIn: CityHeroLink; cta: CityHeroCta };
  copy: {
    headline: string;
    /** Segunda linha, em amarelo, troca palavra por palavra. Frases curtas (até ~15 letras). */
    phrases: string[];
    phraseEvery: number;
    lede: string;
    primary: CityHeroCta;
    secondary: CityHeroLink;
    note: string;
  };
  /** Bairros que o selo "ao vivo" vai trocando. */
  live: { places: string[]; every: number };
  tagline: string;
  /** Conteúdo abaixo do hero (fica dentro da página, com a barra de navegação fixa por cima). */
  children?: ReactNode;
  reducedMotion?: boolean;
}

type Content = Omit<CityHeroProps, "className" | "children">;

const HeroContext = createContext<Content | null>(null);

const useContent = () => {
  const value = useContext(HeroContext);
  if (!value) throw new Error("CityHero fora do provider");
  return value;
};

// Planta da cidade: tamanhos em px do painel, posições em fração dele.
const CITY = {
  spacing: 46,
  spacingSmall: 38,
  spacingLarge: 58,
  angle: -12,
  avenueEvery: 4,
  centerY: 0.55,
  roads: [
    "Av. dos Holandeses",
    "Av. Colares Moreira",
    "Av. Litorânea",
    "Av. Jerônimo de Albuquerque",
    "Av. Daniel de La Touche",
    "Av. Ana Jansen",
    "Av. dos Africanos",
  ],
  districts: [
    { name: "Centro", x: 0.55, y: 0.26 },
    { name: "Ponta d'Areia", x: 0.87, y: 0.2 },
    { name: "Renascença", x: 0.66, y: 0.56 },
    { name: "Calhau", x: 0.91, y: 0.66 },
    { name: "Cohama", x: 0.5, y: 0.84 },
    { name: "Turu", x: 0.8, y: 0.93 },
  ],
  parks: [
    { x: 0.6, y: 0.4 },
    { x: 0.84, y: 0.82 },
    { x: 0.44, y: 0.62 },
    { x: 0.74, y: 0.12 },
  ],
};

// Diferença de preço de cada bairro em relação ao preço base (só ilustração do mapa).
const DISTRICT_OFFSET: Record<string, number> = {
  Centro: 0.1,
  "Ponta d'Areia": 0.2,
  Renascença: -0.1,
  Calhau: 0.15,
  Cohama: -0.25,
  Turu: 0,
};

const FUELS = [
  { id: "gasolina", label: "Gasolina", base: 6.19 },
  { id: "etanol", label: "Etanol", base: 4.59 },
  { id: "diesel", label: "Diesel", base: 6.09 },
];

const TANK_LITERS = 40;

const LENS = { zoom: 1.45, pinY: 0.43 };

// Tipos de veículo que circulam (só visual).
const VEHICLES = ["car", "suv", "bike"];

const CARS = { count: 12, cruise: 0.9, drive: 2.4, minutesPerBlock: 0.45 };

const BOOKING = { search: 1.1, hold: 3.8, press: 0.7 };

const SPLASH = { hold: 1.7, shrink: 0.9, fade: 0.45 };
const INTRO_AT = SPLASH.hold + SPLASH.shrink * 0.6;

const EASE_OUT = [0.22, 1, 0.36, 1] as const;

const money = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL", minimumFractionDigits: 2 });

const priceAt = (district: string, fuel: number) => FUELS[fuel].base + (DISTRICT_OFFSET[district] ?? 0);

// ---------- hooks ----------

// No servidor e no primeiro desenho a consulta "falha"; o valor real chega na hidratação.
const useMediaQuery = (query: string) => {
  const subscribe = useCallback(
    (onChange: () => void) => {
      const list = window.matchMedia(query);
      list.addEventListener("change", onChange);
      return () => list.removeEventListener("change", onChange);
    },
    [query],
  );
  return useSyncExternalStore(
    subscribe,
    () => window.matchMedia(query).matches,
    () => false,
  );
};

const useReducedMotionPref = () => {
  const { reducedMotion } = useContent();
  const system = useMediaQuery("(prefers-reduced-motion: reduce)");
  return reducedMotion ?? system;
};

// ---------- veículos vistos de cima (frente para a direita) ----------

const CarTop = (props: SVGProps<SVGSVGElement>) => (
  <svg viewBox="0 0 44 24" fill="none" aria-hidden {...props}>
    <rect x="1" y="2" width="42" height="20" rx="8" fill="#FFFFFF" stroke="#14161B" strokeOpacity="0.2" />
    <path d="M28 5.5h4.5c2.6 0 4.5 2.9 4.5 6.5s-1.9 6.5-4.5 6.5H28c.9-2 1.4-4.2 1.4-6.5S28.9 7.5 28 5.5Z" fill="#14161B" />
    <path d="M9.5 6h3.2c-.8 1.8-1.2 3.8-1.2 6s.4 4.2 1.2 6H9.5C8 16.6 7.2 14.4 7.2 12S8 7.4 9.5 6Z" fill="#14161B" fillOpacity="0.85" />
    <rect x="14" y="6.5" width="12" height="11" rx="3" fill="#F2ECE1" />
    <rect x="40" y="4.5" width="2" height="4" rx="1" style={{ fill: "var(--gr-accent)" }} />
    <rect x="40" y="15.5" width="2" height="4" rx="1" style={{ fill: "var(--gr-accent)" }} />
  </svg>
);

const SuvTop = (props: SVGProps<SVGSVGElement>) => (
  <svg viewBox="0 0 50 26" fill="none" aria-hidden {...props}>
    <rect x="1" y="2" width="48" height="22" rx="6" style={{ fill: "var(--gr-brand)" }} stroke="#14161B" strokeOpacity="0.4" />
    <path d="M33 5h5c2.8 0 5 3.6 5 8s-2.2 8-5 8h-5c1-2.3 1.5-5 1.5-8S34 7.3 33 5Z" fill="#14161B" fillOpacity="0.55" />
    <path d="M8.5 5.5h3c-.8 2.2-1.2 4.8-1.2 7.5s.4 5.3 1.2 7.5h-3C7.3 18.6 6.6 15.9 6.6 13s.7-5.6 1.9-7.5Z" fill="#14161B" fillOpacity="0.55" />
    <rect x="14" y="6" width="17" height="14" rx="2.5" fill="#14161B" fillOpacity="0.25" />
    <rect x="46" y="4.5" width="2" height="4" rx="1" style={{ fill: "var(--gr-accent)" }} />
    <rect x="46" y="17.5" width="2" height="4" rx="1" style={{ fill: "var(--gr-accent)" }} />
  </svg>
);

const BikeTop = (props: SVGProps<SVGSVGElement>) => (
  <svg viewBox="0 0 40 20" fill="none" aria-hidden {...props}>
    <rect x="3" y="7.5" width="33" height="5" rx="2.5" fill="#14161B" />
    <path d="M31 2.5v15" stroke="#14161B" strokeWidth="2.4" strokeLinecap="round" />
    <ellipse cx="18" cy="10" rx="6.5" ry="7.5" fill="#3A3D45" />
    <circle cx="20.5" cy="10" r="4.6" style={{ fill: "var(--gr-accent)" }} stroke="#14161B" strokeOpacity="0.3" />
  </svg>
);

const VehicleIcon = ({ kind, length, className }: { kind: string; length: number; className?: string }) => {
  const classes = cn("-translate-x-1/2 -translate-y-1/2", className);
  if (kind === "suv") return <SuvTop width={length * 1.1} height={length * 0.57} className={classes} />;
  if (kind === "bike") return <BikeTop width={length * 0.82} height={length * 0.41} className={classes} />;
  return <CarTop width={length} height={length * 0.55} className={classes} />;
};

// ---------- planta da cidade ----------

type CityPlanProps = SVGProps<SVGSVGElement> & {
  variant: "ink" | "app";
  width: number;
  height: number;
  spacing: number;
  angle: number;
  center: { x: number; y: number };
  reach: number;
  avenueEvery: number;
  river: string;
  parks: { i: number; j: number }[];
  labels?: { name: string; x: number; y: number }[];
  roads?: string[];
};

const range = (reach: number) => Array.from({ length: reach * 2 + 1 }, (_, k) => k - reach);

// Um 0–1 pseudoaleatório fixo por quadra, para os tons do papel não mudarem entre renders.
const tone = (i: number, j: number) => {
  const n = Math.sin(i * 127.1 + j * 311.7) * 43758.5453;
  return n - Math.floor(n);
};

const ink = (opacity: number) => ({ fill: "var(--gr-ink)", fillOpacity: opacity });

/**
 * As ruas como um desenho só, em px do painel. Desenhado duas vezes com os mesmos números
 * (papel na página e app no celular), então a tela do celular bate com a página.
 */
const CityPlan = ({
  variant,
  width,
  height,
  spacing,
  angle,
  center,
  reach,
  avenueEvery,
  river,
  parks,
  labels = [],
  roads = [],
  ...props
}: CityPlanProps) => {
  // useId do React 18 tem ":" e isso quebra o url(#...) do pattern
  const id = useId().replace(/:/g, "");
  const app = variant === "app";
  const far = reach * spacing;
  const lines = range(reach);
  const rad = (angle * Math.PI) / 180;
  const gap = spacing * (app ? 0.1 : 0.09);

  const blocks = app
    ? []
    : lines.flatMap((i) =>
        lines
          .map((j) => ({ i, j, shade: tone(i, j) }))
          .filter(({ i: bi, j: bj, shade }) => {
            const cx = center.x + (bi + 0.5) * spacing * Math.cos(rad) - (bj + 0.5) * spacing * Math.sin(rad);
            const cy = center.y + (bi + 0.5) * spacing * Math.sin(rad) + (bj + 0.5) * spacing * Math.cos(rad);
            return shade > 0.28 && cx > -spacing && cx < width + spacing && cy > -spacing && cy < height + spacing;
          }),
      );

  const avenues = lines.filter((k) => k % avenueEvery === 0 && Math.abs(k) < reach - 1);

  return (
    <svg width={width} height={height} viewBox={`0 0 ${width} ${height}`} fill="none" aria-hidden {...props}>
      <defs>
        <pattern id={id} width="7" height="7" patternUnits="userSpaceOnUse">
          <circle cx="3.5" cy="3.5" r="0.9" style={ink(0.16)} />
        </pattern>
      </defs>

      {app && <rect width={width} height={height} style={{ fill: "var(--gr-mapBlock)" }} />}

      <g transform={`translate(${center.x} ${center.y}) rotate(${angle})`}>
        {blocks.map((block) => (
          <rect
            key={`${block.i}:${block.j}`}
            x={block.i * spacing + gap}
            y={block.j * spacing + gap}
            width={spacing - gap * 2}
            height={spacing - gap * 2}
            rx="2"
            style={{ fill: "var(--gr-paperBlock)", fillOpacity: 0.35 + block.shade * 0.65 }}
          />
        ))}

        {parks.map((park) => (
          <g key={`${park.i}:${park.j}`}>
            <rect
              x={park.i * spacing + gap}
              y={park.j * spacing + gap}
              width={spacing * 2 - gap * 2}
              height={spacing - gap * 2}
              rx={app ? spacing * 0.12 : 3}
              style={{ fill: app ? "var(--gr-mapPark)" : "var(--gr-paperPark)" }}
            />
            {!app && (
              <rect
                x={park.i * spacing + gap}
                y={park.j * spacing + gap}
                width={spacing * 2 - gap * 2}
                height={spacing - gap * 2}
                rx="3"
                fill={`url(#${id})`}
              />
            )}
          </g>
        ))}
      </g>

      <path
        d={river}
        strokeWidth={spacing * 0.8}
        strokeLinecap="round"
        style={{ stroke: app ? "var(--gr-mapWater)" : "var(--gr-paperWater)" }}
      />

      <g transform={`translate(${center.x} ${center.y}) rotate(${angle})`}>
        {lines.map((k) => {
          const avenue = k % avenueEvery === 0;
          const stroke = app ? (avenue ? spacing * 0.32 : spacing * 0.2) : avenue ? spacing * 0.2 : 1;
          const paint = app || avenue ? "var(--gr-mapRoad)" : "var(--gr-ink)";
          const opacity = app || avenue ? 1 : 0.07;
          const style = { stroke: paint, strokeOpacity: opacity };

          return (
            <g key={k}>
              <line x1={k * spacing} x2={k * spacing} y1={-far} y2={far} strokeWidth={stroke} style={style} />
              <line x1={-far} x2={far} y1={k * spacing} y2={k * spacing} strokeWidth={stroke} style={style} />
            </g>
          );
        })}

        {/* Cada avenida leva o nome uma vez, ao longo da rua, como num mapa impresso */}
        {!app &&
          roads.length > 0 &&
          avenues.map((k, index) => (
            <g key={`road-${k}`} style={ink(0.32)}>
              <text
                x={k * spacing}
                y={(index % 2 ? 1.5 : -2.5) * spacing}
                transform={`rotate(-90 ${k * spacing} ${(index % 2 ? 1.5 : -2.5) * spacing})`}
                textAnchor="middle"
                dominantBaseline="central"
                fontSize={spacing * 0.15}
                fontWeight="600"
                letterSpacing="0.16em"
              >
                {roads[index % roads.length].toUpperCase()}
              </text>
              <text
                x={(index % 2 ? -1.5 : 2.5) * spacing}
                y={k * spacing}
                textAnchor="middle"
                dominantBaseline="central"
                fontSize={spacing * 0.15}
                fontWeight="600"
                letterSpacing="0.16em"
              >
                {roads[(index + 3) % roads.length].toUpperCase()}
              </text>
            </g>
          ))}
      </g>

      {app &&
        labels.map((label) => (
          <text
            key={label.name}
            x={label.x}
            y={label.y}
            textAnchor="middle"
            className="font-semibold"
            style={ink(0.5)}
            fontSize={spacing * 0.2}
            letterSpacing="0.04em"
          >
            {label.name.toUpperCase()}
          </text>
        ))}
    </svg>
  );
};

// Dois caminhos vazios que o loop reescreve a cada quadro: a prévia pontilhada e a rota amarela.
const RouteLayer = ({
  previewRef,
  routeRef,
  scale = "page",
  ...props
}: SVGProps<SVGSVGElement> & { previewRef: Ref<SVGPathElement>; routeRef: Ref<SVGPathElement>; scale?: "page" | "lens" }) => {
  const lens = scale === "lens";
  return (
    <svg aria-hidden {...props}>
      <path
        ref={previewRef}
        fill="none"
        strokeWidth={lens ? 4 : 3}
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeDasharray={lens ? "1 8" : "1 9"}
        style={{ stroke: "var(--gr-ink)", strokeOpacity: lens ? 0.55 : 0.7 }}
      />
      <path
        ref={routeRef}
        fill="none"
        strokeWidth={lens ? 5 : 4}
        strokeLinecap="round"
        strokeLinejoin="round"
        style={{ stroke: "var(--gr-accent)" }}
      />
    </svg>
  );
};

// Botão escuro com o quadrado amarelo da seta; no hover o amarelo cresce e o texto sobe.
const CtaButton = ({
  href,
  label,
  hoverLabel,
  size = "md",
  className,
}: {
  href: string;
  label: string;
  hoverLabel: string;
  size?: "md" | "sm";
  className?: string;
}) => (
  <a href={href} className={cn("gr-cta gr-focus group", size === "sm" && "gr-cta-sm", className)}>
    <span aria-hidden className="gr-cta-fill" />
    <span className="relative grid overflow-hidden">
      <span className="gr-cta-label gr-cta-label-rest">{label}</span>
      <span aria-hidden className="gr-cta-label gr-cta-label-hover">
        {hoverLabel}
      </span>
    </span>
    <span aria-hidden className="gr-cta-tile">
      <ArrowUpRight className="gr-cta-arrow" strokeWidth={2.4} />
    </span>
  </a>
);

// ---------- cidade e carros ----------

type NodeType = { i: number; j: number };
type PointType = { x: number; y: number };
type CarType = { kind: string; from: NodeType; to: NodeType; t: number; heading: number; queue: NodeType[] };

const createCity = (width: number, height: number, spacing: number) => {
  const angle = (CITY.angle * Math.PI) / 180;
  const cos = Math.cos(angle);
  const sin = Math.sin(angle);
  const center = { x: width / 2, y: height * CITY.centerY };
  const reach = Math.ceil(Math.hypot(width, height) / spacing / 2) + 2;

  const toWorld = (i: number, j: number): PointType => ({
    x: center.x + i * spacing * cos - j * spacing * sin,
    y: center.y + i * spacing * sin + j * spacing * cos,
  });

  const nearestNode = (x: number, y: number): NodeType => {
    const dx = x - center.x;
    const dy = y - center.y;
    return { i: Math.round((dx * cos + dy * sin) / spacing), j: Math.round((-dx * sin + dy * cos) / spacing) };
  };

  const inside = (node: NodeType, margin = spacing) => {
    const p = toWorld(node.i, node.j);
    return p.x > -margin && p.x < width + margin && p.y > -margin && p.y < height + margin;
  };

  const districtAt = (x: number, y: number) =>
    CITY.districts.reduce((best, item) =>
      Math.hypot(item.x * width - x, item.y * height - y) < Math.hypot(best.x * width - x, best.y * height - y) ? item : best,
    ).name;

  return { width, height, spacing, angle, center, reach, toWorld, nearestNode, inside, districtAt };
};

type CityType = ReturnType<typeof createCity>;

const STEPS = [
  { i: 1, j: 0 },
  { i: -1, j: 0 },
  { i: 0, j: 1 },
  { i: 0, j: -1 },
];

const same = (a: NodeType, b: NodeType) => a.i === b.i && a.j === b.j;

// Todos os cruzamentos de a até b pela grade (a fora, b dentro), primeiro no eixo i
const walk = (a: NodeType, b: NodeType) => {
  const steps: NodeType[] = [];
  const cursor = { ...a };
  while (cursor.i !== b.i) {
    cursor.i += Math.sign(b.i - cursor.i);
    steps.push({ ...cursor });
  }
  while (cursor.j !== b.j) {
    cursor.j += Math.sign(b.j - cursor.j);
    steps.push({ ...cursor });
  }
  return steps;
};

/** Carros rodando a esmo; um deles vira o "seu carro" e dirige até o posto. */
const createFleet = (city: CityType) => {
  const cars: CarType[] = [];
  const state = { assigned: -1, target: null as NodeType | null, left: 0, total: 0, arrived: false };

  const randomNode = (): NodeType => {
    for (let k = 0; k < 80; k++) {
      const node = {
        i: Math.floor(Math.random() * city.reach * 2) - city.reach,
        j: Math.floor(Math.random() * city.reach * 2) - city.reach,
      };
      if (city.inside(node, -city.spacing)) return node;
    }
    return { i: 0, j: 0 };
  };

  const roam = (car: CarType) => {
    const back = { i: car.from.i - car.to.i, j: car.from.j - car.to.j };
    const options = STEPS.filter((step) => !(step.i === back.i && step.j === back.j))
      .map((step) => ({ i: car.to.i + step.i, j: car.to.j + step.j }))
      .filter((node) => city.inside(node, -city.spacing * 0.5));
    return options.length ? options[Math.floor(Math.random() * options.length)] : { ...car.from };
  };

  for (let k = 0; k < CARS.count; k++) {
    const from = randomNode();
    const step = STEPS[Math.floor(Math.random() * 4)];
    cars.push({ kind: VEHICLES[k % VEHICLES.length], from, to: { i: from.i + step.i, j: from.j + step.j }, t: Math.random(), heading: 0, queue: [] });
  }

  const position = (car: CarType): PointType => {
    const a = city.toWorld(car.from.i, car.from.j);
    const b = city.toWorld(car.to.i, car.to.j);
    return { x: a.x + (b.x - a.x) * car.t, y: a.y + (b.y - a.y) * car.t };
  };

  const distance = (car: CarType, node: NodeType) => 1 - car.t + Math.abs(node.i - car.to.i) + Math.abs(node.j - car.to.j);

  // Pega o carro comum mais perto, coloca no pin e manda dirigir até o posto.
  const start = (pickup: NodeType, drop: NodeType) => {
    let best = { index: -1, blocks: Infinity };
    cars.forEach((car, index) => {
      if (car.kind !== "car") return;
      const blocks = distance(car, pickup);
      if (blocks < best.blocks) best = { index, blocks };
    });
    if (best.index < 0) return;

    const car = cars[best.index];
    car.from = { ...pickup };
    car.queue = walk(pickup, drop);
    car.to = car.queue.shift() ?? { ...pickup };
    car.t = 0;
    state.assigned = best.index;
    state.target = drop;
    state.arrived = same(pickup, drop);
    state.left = distance(car, drop);
    state.total = state.left;
  };

  // Movimento reduzido: o carro aparece direto no destino
  const finish = () => {
    if (state.assigned < 0 || !state.target) return;
    const car = cars[state.assigned];
    car.from = { ...state.target };
    car.to = { ...state.target };
    car.t = 0;
    car.queue = [];
    state.left = 0;
    state.arrived = true;
  };

  const release = () => {
    if (state.assigned >= 0) cars[state.assigned].queue = [];
    state.assigned = -1;
    state.target = null;
    state.left = 0;
    state.total = 0;
    state.arrived = false;
  };

  const route = (): PointType[] => {
    if (state.assigned < 0 || !state.target) return [];
    const car = cars[state.assigned];
    return [position(car), ...[car.to, ...car.queue].map((node) => city.toWorld(node.i, node.j))];
  };

  const step = (dt: number) => {
    cars.forEach((car, index) => {
      const assigned = index === state.assigned;
      if (assigned && state.arrived) return;

      let move = (assigned ? CARS.drive : CARS.cruise) * dt;
      while (move > 0) {
        const remaining = 1 - car.t;
        if (move < remaining) {
          car.t += move;
          move = 0;
        } else {
          move -= remaining;
          car.from = car.to;
          car.t = 0;
          const next = car.queue.shift();
          if (next) car.to = next;
          else if (assigned) {
            car.to = { ...car.from };
            state.arrived = true;
            move = 0;
          } else car.to = roam(car);
        }
      }

      const a = city.toWorld(car.from.i, car.from.j);
      const b = city.toWorld(car.to.i, car.to.j);
      if (!same(car.from, car.to)) {
        const target = Math.atan2(b.y - a.y, b.x - a.x);
        const turn = Math.atan2(Math.sin(target - car.heading), Math.cos(target - car.heading));
        car.heading += turn * Math.min(1, dt * 10);
      }
    });

    if (state.assigned >= 0 && state.target) {
      state.left = state.arrived ? 0 : distance(cars[state.assigned], state.target);
    }
  };

  return { cars, state, position, start, finish, release, route, step };
};

type FleetType = ReturnType<typeof createFleet>;

// ---------- celular ----------

type Status = "idle" | "finding" | "trip" | "arrived";
type TripType = { name: string; district: string; minutes: number };

const sheet = {
  initial: { opacity: 0, transform: "translateY(10px)" },
  animate: { opacity: 1, transform: "translateY(0px)" },
  exit: { opacity: 0, transform: "translateY(-8px)" },
  transition: { duration: 0.3, ease: EASE_OUT },
};

const TripBar = ({ progress }: { progress: MotionValue<number> }) => {
  const width = useTransform(progress, (value) => `${Math.min(Math.max(value, 0), 1) * 100}%`);
  return (
    <span aria-hidden className="relative mt-3 flex items-center">
      <span className="bg-gr-accent size-2 shrink-0 rounded-full" />
      <span className="bg-gr-ink/10 relative mx-1 h-1 flex-1 rounded-full">
        <m.span style={{ width }} className="bg-gr-accent absolute inset-y-0 left-0 rounded-full" />
        <m.span style={{ left: width }} className="absolute top-1/2">
          <VehicleIcon kind="car" length={18} className="block max-w-none" />
        </m.span>
      </span>
      <Fuel className="size-3 shrink-0" />
    </span>
  );
};

// Cinco estrelas para avaliar o posto depois de chegar
const RateStation = ({ name }: { name: string }) => {
  const [rating, setRating] = useState(0);
  return (
    <div className="gr-rate mt-auto flex w-full items-center justify-between rounded-[11px] px-3 py-2">
      <span className="truncate text-[11px] font-semibold">{rating ? "Valeu!" : `Avalie o ${name}`}</span>
      <span className="flex shrink-0 gap-0.5">
        {Array.from({ length: 5 }, (_, index) => (
          <button
            key={index}
            type="button"
            aria-label={`${index + 1} estrela${index ? "s" : ""}`}
            onClick={() => setRating(index + 1)}
            className="gr-focus cursor-pointer rounded-[4px] p-0.5"
          >
            <Star aria-hidden className={cn("size-4 transition-colors", index < rating ? "fill-gr-accent text-gr-accent" : "text-gr-ink/25")} />
          </button>
        ))}
      </span>
    </div>
  );
};

const holdStill = (event: ReactPointerEvent) => event.stopPropagation();

/** Segurar para ir: o botão enche de amarelo da esquerda com um carro na ponta. Enter ou espaço vão direto. */
const HoldToGo = ({ label, busy, onGo }: { label: string; busy: boolean; onGo: () => void }) => {
  const runRef = useRef<{ stop: () => void } | null>(null);
  const fill = useMotionValue(0);
  const width = useTransform(fill, (value) => `${value * 100}%`);
  const reveal = useTransform(fill, (value) => `inset(0 ${100 - value * 100}% 0 0)`);
  const shown = useTransform(fill, [0, 0.06], [0, 1]);

  const handleStart = (event: ReactPointerEvent<HTMLButtonElement>) => {
    if (busy || event.button !== 0) return;
    runRef.current?.stop();
    runRef.current = animate(fill, 1, {
      duration: BOOKING.press * (1 - fill.get()),
      ease: "linear",
      onComplete: () => {
        onGo();
        fill.set(0);
      },
    });
  };

  const handleStop = () => {
    if (fill.get() >= 1) return;
    runRef.current?.stop();
    runRef.current = animate(fill, 0, { duration: 0.25, ease: EASE_OUT });
  };

  const handleKey = (event: ReactKeyboardEvent<HTMLButtonElement>) => {
    if (busy || (event.key !== "Enter" && event.key !== " ")) return;
    event.preventDefault();
    onGo();
  };

  return (
    <button
      type="button"
      disabled={busy}
      onPointerDown={handleStart}
      onPointerUp={handleStop}
      onPointerLeave={handleStop}
      onPointerCancel={handleStop}
      onKeyDown={handleKey}
      aria-label={busy ? label : `${label}. Segure, ou aperte Enter`}
      className="gr-hold gr-focus relative mt-3 flex h-10 w-full cursor-pointer select-none items-center justify-center overflow-hidden rounded-[11px] text-[13px] font-semibold disabled:cursor-progress"
    >
      <m.span aria-hidden style={{ scaleX: fill }} className="bg-gr-accent absolute inset-0 origin-left" />
      <span className="relative flex items-center gap-2 text-white">
        {busy && <LoaderCircle aria-hidden className="size-4 animate-spin" />}
        {label}
      </span>
      <m.span aria-hidden style={{ clipPath: reveal }} className="text-gr-ink absolute inset-0 flex items-center justify-center gap-2">
        {busy && <LoaderCircle className="size-4 animate-spin" />}
        {label}
      </m.span>
      <m.span aria-hidden style={{ left: width, opacity: shown }} className="absolute top-1/2">
        <VehicleIcon kind="car" length={22} />
      </m.span>
    </button>
  );
};

type PhoneLensProps = {
  city: CityType;
  river: string;
  parks: { i: number; j: number }[];
  screenRef: RefObject<HTMLDivElement>;
  mapRef: RefObject<HTMLDivElement>;
  routeRef: RefObject<SVGPathElement>;
  previewRef: RefObject<SVGPathElement>;
  carRefs: RefObject<(HTMLDivElement | null)[]>;
  district: string;
  minutes: number;
  trip: TripType | null;
  progress: MotionValue<number>;
  status: Status;
  fuel: number;
  onFuel: (index: number) => void;
  onGo: () => void;
};

/** O FuelFinder num celular que é janela para a cidade. */
const PhoneLens = ({
  city,
  river,
  parks,
  screenRef,
  mapRef,
  routeRef,
  previewRef,
  carRefs,
  district,
  minutes,
  trip,
  progress,
  status,
  fuel,
  onFuel,
  onGo,
}: PhoneLensProps) => {
  const plan = useMemo(
    () => (
      <CityPlan
        variant="app"
        width={city.width}
        height={city.height}
        spacing={city.spacing}
        angle={CITY.angle}
        center={city.center}
        reach={city.reach}
        avenueEvery={CITY.avenueEvery}
        river={river}
        parks={parks}
        labels={CITY.districts.map((item) => ({ name: item.name, x: item.x * city.width, y: item.y * city.height }))}
      />
    ),
    [city, river, parks],
  );

  const planning = status === "idle" || status === "finding";
  const priceFor = (index: number) => priceAt(trip?.district ?? district, index);

  return (
    <div className="gr-phone relative">
      <div className="gr-bezel">
        <div ref={screenRef} className="gr-screen relative overflow-hidden">
          <div className="absolute inset-0">
            {/* A cidade nas cores do app, movida e ampliada pelo loop para bater com a página */}
            <div ref={mapRef} className="absolute left-0 top-0 origin-top-left will-change-transform">
              {plan}
            </div>

            <RouteLayer previewRef={previewRef} routeRef={routeRef} scale="lens" className="absolute inset-0 size-full overflow-visible" />

            {Array.from({ length: CARS.count }, (_, index) => (
              <div
                key={index}
                ref={(el) => {
                  if (carRefs.current) carRefs.current[index] = el;
                }}
                className="absolute left-0 top-0 will-change-transform"
              >
                <VehicleIcon kind={VEHICLES[index % VEHICLES.length]} length={24} className="gr-lens-car" />
              </div>
            ))}

            {/* Pin de onde você está */}
            {planning && (
              <div className="absolute left-1/2" style={{ top: `${LENS.pinY * 100}%` }}>
                <span className="gr-pin-shadow absolute left-0 top-0 h-[6px] w-[16px] -translate-x-1/2 -translate-y-1/2 rounded-full" />
                <div className="absolute bottom-0 left-0 flex -translate-x-1/2 flex-col items-center">
                  <span className="bg-gr-ink mb-1.5 whitespace-nowrap rounded-full px-2.5 py-1 text-[11px] font-semibold text-white">
                    {trip ? `${trip.minutes} min` : "Você"}
                  </span>
                  <span className="bg-gr-accent border-gr-ink grid size-[18px] place-items-center rounded-full border-[2.5px]">
                    <span className="bg-gr-ink size-[5px] rounded-full" />
                  </span>
                  <span className="bg-gr-ink h-[10px] w-[2px] rounded-full" />
                </div>
              </div>
            )}
          </div>

          <span aria-hidden className="gr-screen-top pointer-events-none absolute inset-x-0 top-0 z-10 h-[150px]" />

          <div className="text-gr-ink pointer-events-none absolute inset-x-0 top-0 z-10 flex items-center justify-between px-5 pt-[11px] text-[11px] font-semibold">
            <span>9:41</span>
            <span className="flex items-center gap-1">
              <Signal aria-hidden className="size-3" />
              <Wifi aria-hidden className="size-3" />
              <BatteryFull aria-hidden className="size-3.5" />
            </span>
          </div>
          <span className="absolute left-1/2 top-[8px] z-10 h-[20px] w-[72px] -translate-x-1/2 rounded-full bg-black" />

          <div className="absolute inset-x-3 top-[38px] z-10">
            <div className="flex items-center justify-between px-1">
              <span className="flex items-center gap-1.5 text-[13px] tracking-[-0.02em]">
                <LogoMark className="size-[20px]" />
                <Wordmark className="text-[13px]" />
              </span>
              <span className="gr-avatar grid size-6 place-items-center rounded-full text-[9px] font-bold">Eu</span>
            </div>
            <div className="gr-search mt-2 rounded-[12px] px-3 py-2">
              <span className="flex items-center gap-2">
                <MapPin aria-hidden className="size-3.5 shrink-0" />
                <span className="min-w-0">
                  <span className="text-gr-grey block text-[9.5px] leading-tight">Você está em</span>
                  <AnimatePresence mode="popLayout" initial={false}>
                    <m.span
                      key={district}
                      initial={{ opacity: 0, transform: "translateY(6px)" }}
                      animate={{ opacity: 1, transform: "translateY(0px)" }}
                      exit={{ opacity: 0, transform: "translateY(-6px)" }}
                      transition={{ duration: 0.25, ease: EASE_OUT }}
                      className="block truncate text-[12.5px] font-semibold leading-tight"
                    >
                      {district}
                    </m.span>
                  </AnimatePresence>
                </span>
              </span>
              <span className="border-gr-line mt-1.5 flex items-center gap-2 border-t pt-1.5">
                <Fuel aria-hidden className="size-3.5 shrink-0" />
                <span className={cn("truncate text-[11.5px]", trip ? "font-semibold" : "text-gr-grey")}>
                  {trip ? trip.name : "Toque no mapa e escolha o posto"}
                </span>
              </span>
            </div>
          </div>

          {/* A folha de baixo: escolher e ir, depois a navegação, depois a chegada */}
          <div
            onPointerDown={holdStill}
            className="gr-sheet absolute inset-x-0 bottom-0 z-10 flex min-h-[33%] flex-col rounded-t-[22px] px-3.5 pb-3 pt-2"
          >
            <span className="bg-gr-ink/15 mx-auto mb-2 block h-1 w-8 shrink-0 rounded-full" />

            <AnimatePresence mode="wait" initial={false}>
              {planning && (
                <m.div key="plan" {...sheet} className="flex min-h-0 flex-1 flex-col">
                  <div className="flex items-baseline justify-between gap-2">
                    <p className="truncate text-[13px] font-semibold leading-tight">{trip ? `Até o ${trip.name}` : "Combustível"}</p>
                    <span className="text-gr-grey shrink-0 text-[10.5px]">{trip ? `${trip.minutes} min` : "preço do dia"}</span>
                  </div>
                  <div role="radiogroup" aria-label="Combustível" className="mt-2 grid grid-cols-3 gap-1.5">
                    {FUELS.map((item, index) => (
                      <button
                        key={item.id}
                        type="button"
                        role="radio"
                        aria-checked={index === fuel}
                        disabled={status === "finding"}
                        onClick={() => onFuel(index)}
                        className={cn(
                          "gr-focus flex cursor-pointer flex-col items-center rounded-[12px] border py-1.5 transition-colors duration-200",
                          index === fuel ? "border-gr-ink bg-gr-accent/10" : "border-gr-line hover:border-gr-ink/30",
                        )}
                      >
                        <Fuel aria-hidden className="size-4" />
                        <span className="mt-0.5 text-[11px] font-semibold">{item.label}</span>
                        <span className="text-gr-grey text-[10px]">{money.format(priceFor(index))}</span>
                      </button>
                    ))}
                  </div>
                  <div className="border-gr-line mt-2 flex items-center gap-2 border-t pt-2 text-[11px]">
                    <span className="gr-pay-mark flex h-5 shrink-0 items-center rounded-[5px] px-1.5 text-[9px] font-semibold">{TANK_LITERS} L</span>
                    <span className="text-gr-grey min-w-0 flex-1 truncate">Tanque cheio</span>
                    <span className="font-semibold">{money.format(priceFor(fuel) * TANK_LITERS)}</span>
                  </div>
                  <HoldToGo
                    label={status === "finding" ? "Calculando a rota" : trip ? "Segure para ir ao posto" : "Segure para ir ao mais perto"}
                    busy={status === "finding"}
                    onGo={onGo}
                  />
                </m.div>
              )}

              {status === "trip" && (
                <m.div key="trip" {...sheet} className="flex min-h-0 flex-1 flex-col">
                  <span className="text-gr-grey flex items-center gap-1.5 text-[10px] font-semibold uppercase tracking-[0.06em]">
                    <Navigation aria-hidden className="text-gr-ink size-3" />
                    Navegando
                  </span>
                  <p className="mt-1.5 text-[17px] font-semibold leading-none tracking-[-0.02em]">
                    {minutes} min até o {trip?.name}
                  </p>
                  <TripBar progress={progress} />
                  <div className="text-gr-grey mt-1 flex justify-between text-[9.5px]">
                    <span>Você</span>
                    <span>{trip?.name}</span>
                  </div>
                  <div className="border-gr-line mt-2 flex items-center gap-2 border-t pt-2 text-[11px]">
                    <Fuel aria-hidden className="size-3.5 shrink-0" />
                    <span className="min-w-0 flex-1 truncate font-semibold">
                      {FUELS[fuel].label} {money.format(priceFor(fuel))}/L
                    </span>
                  </div>
                  <div className="mt-auto grid grid-cols-2 gap-1.5 pt-2">
                    {[
                      { label: "Voz ligada", Icon: Volume2 },
                      { label: "Compartilhar", Icon: Share2 },
                    ].map(({ label, Icon }) => (
                      <span key={label} className="gr-action flex items-center justify-center gap-1.5 rounded-[10px] py-2">
                        <Icon aria-hidden className="size-3.5" />
                        <span className="text-[10.5px] font-semibold">{label}</span>
                      </span>
                    ))}
                  </div>
                </m.div>
              )}

              {status === "arrived" && (
                <m.div key="arrived" {...sheet} className="flex min-h-0 flex-1 flex-col items-center text-center">
                  <m.span
                    initial={{ transform: "scale(0.5)" }}
                    animate={{ transform: "scale(1)" }}
                    transition={{ type: "spring", stiffness: 420, damping: 16 }}
                    className="bg-gr-accent grid size-9 place-items-center rounded-full"
                  >
                    <Check aria-hidden className="size-[18px]" strokeWidth={3} />
                  </m.span>
                  <p className="mt-2 text-[16px] font-semibold leading-tight tracking-[-0.02em]">Você chegou ao {trip?.name}!</p>
                  <p className="text-gr-grey mt-0.5 text-[10.5px]">
                    {FUELS[fuel].label} a {money.format(priceFor(fuel))}/L · bom abastecimento
                  </p>
                  <RateStation name={trip?.name ?? "posto"} />
                </m.div>
              )}
            </AnimatePresence>
          </div>
        </div>
      </div>
    </div>
  );
};

// ---------- palco: a cidade inteira ----------

type ReadingType = { district: string; minutes: number; blocks: number };

const riverPath = (width: number, height: number) =>
  `M ${width * 0.36} ${height * 1.04} C ${width * 0.5} ${height * 0.74}, ${width * 0.6} ${height * 0.66}, ${width * 0.74} ${height * 0.5} S ${width * 0.93} ${height * 0.12}, ${width * 1.04} ${height * 0.02}`;

const pathFrom = (points: PointType[]) =>
  points.map((point, index) => `${index ? "L" : "M"}${point.x.toFixed(1)} ${point.y.toFixed(1)}`).join(" ");

// Sem posto escolhido: vai para um cruzamento a algumas quadras do pin
const nearbyStation = (city: CityType, from: NodeType): NodeType => {
  const tries = [
    { i: 4, j: -3 },
    { i: -4, j: -3 },
    { i: 4, j: 3 },
    { i: -4, j: 3 },
    { i: 2, j: -2 },
  ];
  for (const t of tries) {
    const node = { i: from.i + t.i, j: from.j + t.j };
    if (city.inside(node, -city.spacing)) return node;
  }
  return { i: from.i + 2, j: from.j };
};

const CityStage = ({ reduceMotion, start }: { reduceMotion: boolean; start: number }) => {
  const [city, setCity] = useState<CityType | null>(null);
  const [status, setStatus] = useState<Status>("idle");
  const [fuel, setFuel] = useState(0);
  const [dropoff, setDropoff] = useState<NodeType | null>(null);
  const [hover, setHover] = useState<string | null>(null);
  const [reading, setReading] = useState<ReadingType>({ district: CITY.districts[2].name, minutes: 0, blocks: 0 });

  const stageRef = useRef<HTMLDivElement>(null);
  const phoneRef = useRef<HTMLDivElement>(null);
  const screenRef = useRef<HTMLDivElement>(null);
  const mapRef = useRef<HTMLDivElement>(null);
  const routeRef = useRef<SVGPathElement>(null);
  const previewRef = useRef<SVGPathElement>(null);
  const pageRouteRef = useRef<SVGPathElement>(null);
  const pagePreviewRef = useRef<SVGPathElement>(null);
  const pageCarRef = useRef<HTMLDivElement>(null);
  const cursorRef = useRef<HTMLDivElement>(null);
  const carRefs = useRef<(HTMLDivElement | null)[]>([]);
  const fleetRef = useRef<FleetType | null>(null);
  const statusRef = useRef<Status>("idle");
  const dropoffRef = useRef<NodeType | null>(null);
  const timersRef = useRef<ReturnType<typeof setTimeout>[]>([]);

  const progress = useMotionValue(0);

  const river = useMemo(() => (city ? riverPath(city.width, city.height) : ""), [city]);
  const parks = useMemo(() => (city ? CITY.parks.map((park) => city.nearestNode(park.x * city.width, park.y * city.height)) : []), [city]);

  const plan = useMemo(
    () =>
      city ? (
        <CityPlan
          variant="ink"
          width={city.width}
          height={city.height}
          spacing={city.spacing}
          angle={CITY.angle}
          center={city.center}
          reach={city.reach}
          avenueEvery={CITY.avenueEvery}
          river={river}
          parks={parks}
          roads={CITY.roads}
          className="absolute inset-0"
        />
      ) : null,
    [city, river, parks],
  );

  const dropPoint = city && dropoff ? city.toWorld(dropoff.i, dropoff.j) : null;
  const dropDistrict = city && dropPoint ? city.districtAt(dropPoint.x, dropPoint.y) : "";
  const showCar = status === "trip" || status === "arrived";

  const trip: TripType | null = dropoff
    ? { name: `Posto ${dropDistrict}`, district: dropDistrict, minutes: Math.max(1, Math.ceil(reading.blocks * 0.6)) }
    : null;

  useEffect(() => {
    statusRef.current = status;
  }, [status]);

  useEffect(() => {
    dropoffRef.current = dropoff;
  }, [dropoff]);

  // Painel com tamanho novo redesenha a cidade e recoloca os carros
  useEffect(() => {
    const stage = stageRef.current;
    if (!stage) return;
    let size = { width: 0, height: 0 };

    const observer = new ResizeObserver(([entry]) => {
      const { width, height } = entry.contentRect;
      // A barra de endereço do celular aparecendo/sumindo só mexe um pouco na altura
      if (width === size.width && Math.abs(height - size.height) < 140 && statusRef.current !== "idle") return;
      size = { width, height };
      const spacing = width >= 1800 ? CITY.spacingLarge : width >= 1024 ? CITY.spacing : CITY.spacingSmall;
      const next = createCity(width, height, spacing);
      timersRef.current.forEach(clearTimeout);
      timersRef.current = [];
      fleetRef.current = createFleet(next);
      setCity(next);
      setStatus("idle");
      setDropoff(null);
    });

    observer.observe(stage);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    const timers = timersRef.current;
    return () => timers.forEach(clearTimeout);
  }, []);

  // Um loop só move tudo: carros no celular, a vista, as rotas e as leituras.
  // Roda enquanto o palco está na tela e a aba visível.
  useEffect(() => {
    const stage = stageRef.current;
    if (!city || !stage) return;

    let frame = 0;
    let onScreen = true;
    let last = performance.now();
    let lastReading = "";
    const box = { width: 0, height: 0, left: 0, top: 0 };

    const measure = () => {
      const phone = phoneRef.current;
      const screen = screenRef.current;
      if (!phone || !screen) return;
      box.width = screen.offsetWidth;
      box.height = screen.offsetHeight;
      box.left = phone.offsetLeft + screen.offsetLeft;
      box.top = phone.offsetTop + screen.offsetTop;
    };

    measure();

    const section = stage.parentElement;
    const layoutObserver = new ResizeObserver(measure);
    const styleObserver = new MutationObserver(measure);
    layoutObserver.observe(stage);
    if (phoneRef.current) layoutObserver.observe(phoneRef.current);
    if (screenRef.current) layoutObserver.observe(screenRef.current);
    if (section) styleObserver.observe(section, { attributes: true, attributeFilter: ["style"] });
    window.addEventListener("resize", measure);
    document.fonts?.ready.then(measure);

    const loop = (now: number) => {
      const dt = Math.min((now - last) / 1000, 0.05);
      const fleet = fleetRef.current;
      last = now;

      if (fleet && box.width) {
        if (!reduceMotion) fleet.step(dt);
        else if (fleet.state.assigned >= 0 && !fleet.state.arrived) fleet.finish();

        const pin = { x: box.width / 2, y: box.height * LENS.pinY };
        const assigned = fleet.state.assigned >= 0 ? fleet.position(fleet.cars[fleet.state.assigned]) : null;
        const focus = { x: box.left + pin.x, y: box.top + pin.y };
        const toScreen = (point: PointType) => ({
          x: (point.x - focus.x) * LENS.zoom + pin.x,
          y: (point.y - focus.y) * LENS.zoom + pin.y,
        });

        if (mapRef.current) {
          mapRef.current.style.transform = `translate(${pin.x - focus.x * LENS.zoom}px, ${pin.y - focus.y * LENS.zoom}px) scale(${LENS.zoom})`;
        }

        fleet.cars.forEach((car, index) => {
          const seen = toScreen(fleet.position(car));
          const icon = carRefs.current[index];
          if (icon) icon.style.transform = `translate(${seen.x}px, ${seen.y}px) rotate(${car.heading}rad)`;
        });

        // Na página só aparece o seu carro
        if (pageCarRef.current && assigned) {
          const car = fleet.cars[fleet.state.assigned];
          pageCarRef.current.style.transform = `translate(${assigned.x}px, ${assigned.y}px) rotate(${car.heading}rad)`;
        }

        const route = fleet.route();
        progress.set(fleet.state.total > 0 ? 1 - fleet.state.left / fleet.state.total : 0);
        routeRef.current?.setAttribute("d", route.length > 1 ? pathFrom(route.map(toScreen)) : "");
        pageRouteRef.current?.setAttribute("d", route.length > 1 ? pathFrom(route) : "");

        const node = city.nearestNode(focus.x, focus.y);
        const drop = dropoffRef.current;
        const planning = statusRef.current === "idle" || statusRef.current === "finding";

        // Antes de ir, uma linha pontilhada mostra o caminho do pin até o posto
        const preview = drop && planning ? [node, ...walk(node, drop)].map((step) => city.toWorld(step.i, step.j)) : [];
        previewRef.current?.setAttribute("d", preview.length > 1 ? pathFrom(preview.map(toScreen)) : "");
        pagePreviewRef.current?.setAttribute("d", preview.length > 1 ? pathFrom(preview) : "");

        const next: ReadingType = {
          district: city.districtAt(focus.x, focus.y),
          minutes: Math.max(1, Math.ceil(fleet.state.left * CARS.minutesPerBlock)),
          blocks: drop ? Math.abs(drop.i - node.i) + Math.abs(drop.j - node.j) : 0,
        };
        const key = `${next.district}|${next.minutes}|${next.blocks}`;
        if (key !== lastReading) {
          lastReading = key;
          setReading((previous) => (planning ? next : { ...next, blocks: previous.blocks }));
        }

        if (fleet.state.arrived && statusRef.current === "trip") {
          statusRef.current = "arrived";
          setStatus("arrived");
        }
      }

      frame = requestAnimationFrame(loop);
    };

    const sync = () => {
      const run = onScreen && !document.hidden;
      if (run && !frame) {
        last = performance.now();
        frame = requestAnimationFrame(loop);
      } else if (!run && frame) {
        cancelAnimationFrame(frame);
        frame = 0;
      }
    };

    const observer = new IntersectionObserver(([entry]) => {
      onScreen = entry.isIntersecting;
      sync();
    });

    frame = requestAnimationFrame(loop);
    observer.observe(stage);
    document.addEventListener("visibilitychange", sync);

    return () => {
      cancelAnimationFrame(frame);
      observer.disconnect();
      layoutObserver.disconnect();
      styleObserver.disconnect();
      window.removeEventListener("resize", measure);
      document.removeEventListener("visibilitychange", sync);
    };
  }, [city, progress, reduceMotion]);

  // Depois de chegar, segura a mensagem e volta tudo ao começo
  useEffect(() => {
    if (status !== "arrived") return;
    const timer = setTimeout(() => {
      fleetRef.current?.release();
      setStatus("idle");
      setDropoff(null);
    }, BOOKING.hold * 1000);
    return () => clearTimeout(timer);
  }, [status]);

  const handleGo = () => {
    const fleet = fleetRef.current;
    const phone = phoneRef.current;
    const screen = screenRef.current;
    if (!fleet || !phone || !screen || !city) return;

    const focusX = phone.offsetLeft + screen.offsetLeft + screen.offsetWidth / 2;
    const focusY = phone.offsetTop + screen.offsetTop + screen.offsetHeight * LENS.pinY;
    const pickup = city.nearestNode(focusX, focusY);
    const drop = dropoffRef.current ?? nearbyStation(city, pickup);

    setDropoff(drop);
    setStatus("finding");

    timersRef.current.push(
      setTimeout(() => {
        // A cidade pode ter sido refeita enquanto isso
        if (fleetRef.current !== fleet) return;
        fleet.start(pickup, drop);
        setStatus("trip");
      }, BOOKING.search * 1000),
    );
  };

  const onPhone = (target: EventTarget | null) => target instanceof Element && !!target.closest(".gr-phone-spot");

  // A coluna do texto é para ler: sem destino nem etiqueta perto dela
  const onCopy = (stage: HTMLElement, clientX: number, clientY: number) => {
    const copy = stage.parentElement?.querySelector(".gr-copy")?.getBoundingClientRect();
    const margin = 24;
    return !!copy && clientX > copy.left - margin && clientX < copy.right + margin && clientY > copy.top - margin && clientY < copy.bottom + margin;
  };

  const handleTap = (event: ReactMouseEvent<HTMLDivElement>) => {
    if (!city || onPhone(event.target) || status !== "idle") return;
    if (onCopy(event.currentTarget, event.clientX, event.clientY)) return;
    const box = event.currentTarget.getBoundingClientRect();
    setDropoff(city.nearestNode(event.clientX - box.left, event.clientY - box.top));
  };

  const handlePointer = (event: ReactPointerEvent<HTMLDivElement>) => {
    const tag = cursorRef.current;
    if (!city || !tag) return;
    const free = event.pointerType === "mouse" && !onPhone(event.target) && status === "idle" && !onCopy(event.currentTarget, event.clientX, event.clientY);
    const box = event.currentTarget.getBoundingClientRect();
    const px = event.clientX - box.left;
    const py = event.clientY - box.top;
    tag.style.transform = `translate(${px}px, ${py}px)`;
    tag.style.opacity = free ? "1" : "0";
    event.currentTarget.style.cursor = free ? "crosshair" : "";
    const name = free ? city.districtAt(px, py) : null;
    if (name !== hover) setHover(name);
  };

  const handleLeave = () => {
    if (cursorRef.current) cursorRef.current.style.opacity = "0";
    setHover(null);
  };

  return (
    <div ref={stageRef} onClick={handleTap} onPointerMove={handlePointer} onPointerLeave={handleLeave} className="absolute inset-0">
      {city && (
        <>
          {/* A cidade se desenha em anel a partir do celular, depois que a tela acende */}
          <m.div
            key={start}
            aria-hidden
            initial={{ "--gr-reveal": reduceMotion ? "170%" : "0%" } as never}
            animate={{ "--gr-reveal": "170%" } as never}
            transition={{ duration: reduceMotion ? 0 : 1.8, delay: reduceMotion ? 0 : start, ease: EASE_OUT }}
            className="gr-reveal pointer-events-none absolute inset-0"
          >
            <div className="gr-plan absolute inset-0">
              {plan}
              {CITY.districts.map((item) => (
                <span
                  key={item.name}
                  style={{ left: `${item.x * 100}%`, top: `${item.y * 100}%` }}
                  className={cn(
                    "gr-district font-gr-display absolute -translate-x-1/2 -translate-y-1/2 whitespace-nowrap font-bold",
                    item.name === reading.district && "gr-district-on",
                    item.name === hover && item.name !== reading.district && "gr-district-hover",
                  )}
                >
                  {item.name}
                </span>
              ))}
              <RouteLayer previewRef={pagePreviewRef} routeRef={pageRouteRef} className="absolute inset-0 size-full overflow-visible" />
            </div>
          </m.div>

          {/* A bandeira do posto escolhido, com preço e tempo */}
          <AnimatePresence>
            {dropPoint && trip && (
              <m.div
                key={`${dropoff?.i}:${dropoff?.j}`}
                initial={{ opacity: 0, transform: "translateY(-16px) scale(0.8)" }}
                animate={{ opacity: 1, transform: "translateY(0px) scale(1)" }}
                exit={{ opacity: 0, transform: "translateY(0px) scale(0.8)" }}
                transition={{ type: "spring", stiffness: 420, damping: 24 }}
                style={{ left: dropPoint.x, top: dropPoint.y }}
                className="pointer-events-none absolute z-10"
              >
                {/* Perto da borda (comum no celular), a etiqueta abre para dentro em vez de centralizar */}
                <span
                  className={cn(
                    "gr-flag absolute bottom-[18px] left-0 flex items-center gap-2 whitespace-nowrap rounded-full py-1.5 pl-1.5 pr-3.5 text-[12.5px] font-semibold",
                    dropPoint.x < 130 ? "-translate-x-4" : dropPoint.x > city.width - 130 ? "-translate-x-[calc(100%-16px)]" : "-translate-x-1/2",
                  )}
                >
                  <span className="bg-gr-ink grid size-6 place-items-center rounded-full text-white">
                    <Fuel aria-hidden className="size-3" />
                  </span>
                  {trip.name}
                  <span className="text-gr-grey font-medium">
                    {money.format(priceAt(trip.district, fuel))} · {trip.minutes} min
                  </span>
                </span>
                <span className="gr-flag-stem absolute bottom-0 left-0 h-[18px] w-[2px] -translate-x-1/2" />
                <span className="bg-gr-ink absolute left-0 top-0 size-2.5 -translate-x-1/2 -translate-y-1/2 rounded-full" />
              </m.div>
            )}
          </AnimatePresence>

          <div
            ref={pageCarRef}
            aria-hidden
            className={cn(
              "pointer-events-none absolute left-0 top-0 z-10 transition-opacity duration-300 will-change-transform",
              showCar ? "opacity-100" : "opacity-0",
            )}
          >
            <VehicleIcon kind="car" length={26} className="gr-lens-car" />
          </div>

          <div
            ref={cursorRef}
            aria-hidden
            className={cn("pointer-events-none absolute left-0 top-0 z-10 opacity-0 transition-opacity duration-200", status !== "idle" && "invisible")}
          >
            <span className="gr-cursor-ring absolute left-0 top-0 size-7 -translate-x-1/2 -translate-y-1/2 rounded-full" />
            <span className="gr-cursor-tag absolute left-4 top-4 whitespace-nowrap rounded-full px-3 py-1.5 text-[12px] font-semibold">
              Posto {hover}
            </span>
          </div>

          {/* O celular fica parado; a entrada roda num invólucro de dentro para não mexer na vista */}
          <div ref={phoneRef} className="gr-phone-spot absolute z-20">
            <span aria-hidden className="gr-phone-glow pointer-events-none absolute" />
            <m.div
              initial={reduceMotion ? false : { opacity: 0, transform: "translateY(-70px) rotate(-5deg)" }}
              animate={{ opacity: 1, transform: "translateY(0px) rotate(0deg)" }}
              transition={{ type: "spring", stiffness: 120, damping: 16, delay: 0.15 }}
              className="relative"
            >
              <PhoneLens
                city={city}
                river={river}
                parks={parks}
                screenRef={screenRef}
                mapRef={mapRef}
                routeRef={routeRef}
                previewRef={previewRef}
                carRefs={carRefs}
                district={reading.district}
                minutes={reading.minutes}
                trip={trip}
                progress={progress}
                status={status}
                fuel={fuel}
                onFuel={setFuel}
                onGo={handleGo}
              />
            </m.div>
          </div>
        </>
      )}
    </div>
  );
};

// ---------- texto do hero ----------

// Começa em 1% (não 0) para o texto já ser pintado debaixo da intro e contar no LCP
const HIDDEN = { opacity: 0.01, transform: "translateY(16px)" };

const rise = (delay: number, ready: boolean) => ({
  initial: HIDDEN,
  animate: ready ? { opacity: 1, transform: "translateY(0px)" } : HIDDEN,
  transition: { duration: 0.7, delay, ease: EASE_OUT },
});

const subscribeNever = () => () => {};

/** Chama run a cada every ms (a primeira depois de first ms), só com o alvo na tela e a aba visível. */
const repeatWhileShown = (target: Element, every: number, first: number, run: () => void) => {
  let timer: ReturnType<typeof setTimeout> | undefined;
  let onScreen = true;
  let due = first;
  let since = 0;

  const schedule = () => {
    since = performance.now();
    timer = setTimeout(() => {
      run();
      due = every;
      schedule();
    }, due);
  };

  const sync = () => {
    const go = onScreen && !document.hidden;
    if (go && timer === undefined) schedule();
    else if (!go && timer !== undefined) {
      clearTimeout(timer);
      timer = undefined;
      due = Math.max(0, due - (performance.now() - since));
    }
  };

  const observer = new IntersectionObserver(([entry]) => {
    onScreen = entry.isIntersecting;
    sync();
  });

  schedule();
  observer.observe(target);
  document.addEventListener("visibilitychange", sync);

  return () => {
    clearTimeout(timer);
    observer.disconnect();
    document.removeEventListener("visibilitychange", sync);
  };
};

// Uma frase, palavra por palavra: cada uma sobe saindo do desfoque e sai subindo e desfocando
const Phrase = ({ text }: { text: string }) => (
  <span className="gr-phrase inline-flex flex-wrap gap-x-[0.26em]">
    {text.split(" ").map((word, index) => (
      <m.span
        key={`${word}-${index}`}
        initial={{ opacity: 0, transform: "translateY(0.35em)", filter: "blur(10px)" }}
        animate={{ opacity: 1, transform: "translateY(0px)", filter: "blur(0px)" }}
        exit={{
          opacity: 0,
          transform: "translateY(-0.3em)",
          filter: "blur(10px)",
          transition: { duration: 0.4, delay: index * 0.05, ease: [0.4, 0, 1, 1] },
        }}
        transition={{ duration: 0.75, delay: 0.15 + index * 0.09, ease: EASE_OUT }}
        className="inline-block"
      >
        {word}
      </m.span>
    ))}
  </span>
);

const HeroCopy = ({ reduceMotion, start }: { reduceMotion: boolean; start: number }) => {
  const { copy, live } = useContent();
  const [phrase, setPhrase] = useState(0);
  const [place, setPlace] = useState(0);
  const rootRef = useRef<HTMLDivElement>(null);

  // false no servidor e na hidratação, true logo depois: a entrada começa uma vez só
  const ready = useSyncExternalStore(subscribeNever, () => true, () => false);
  const at = (delay: number) => (reduceMotion ? 0 : start + delay);

  useEffect(() => {
    const root = rootRef.current;
    if (reduceMotion || !root || copy.phrases.length < 2) return;
    return repeatWhileShown(root, copy.phraseEvery * 1000, (start + 1.4 + copy.phraseEvery) * 1000, () =>
      setPhrase((value) => (value + 1) % copy.phrases.length),
    );
  }, [reduceMotion, start, copy.phraseEvery, copy.phrases.length]);

  useEffect(() => {
    const root = rootRef.current;
    if (reduceMotion || !root || live.places.length < 2) return;
    return repeatWhileShown(root, live.every * 1000, live.every * 1000, () => setPlace((value) => (value + 1) % live.places.length));
  }, [reduceMotion, live.every, live.places.length]);

  return (
    <div ref={rootRef} className="gr-copy pointer-events-auto relative z-10 flex flex-col items-start">
      {/* Selo ao vivo: o preço do dia, bairro por bairro */}
      <m.p {...rise(at(0), ready)} className="gr-ticker flex items-center gap-2.5 rounded-[12px] py-1.5 pl-1.5 pr-3.5 text-[13px]">
        <span className="gr-ticker-tag flex items-center gap-1.5 rounded-[8px] px-2 py-1 text-[10.5px] font-bold tracking-[0.12em]">
          <span aria-hidden className="gr-live-dot" />
          AO VIVO
        </span>
        <span className="text-gr-ink/70">
          Preço do dia em{" "}
          <span className="relative inline-grid overflow-hidden align-bottom">
            {live.places.map((item) => (
              <span key={item} aria-hidden className="invisible col-start-1 row-start-1 font-semibold">
                {item}
              </span>
            ))}
            <AnimatePresence mode="popLayout" initial={false}>
              <m.span
                key={live.places[place]}
                initial={{ transform: "translateY(100%)", opacity: 0 }}
                animate={{ transform: "translateY(0%)", opacity: 1 }}
                exit={{ transform: "translateY(-100%)", opacity: 0 }}
                transition={{ duration: 0.45, ease: EASE_OUT }}
                className="text-gr-ink col-start-1 row-start-1 inline-block font-semibold"
              >
                {live.places[place]}
              </m.span>
            </AnimatePresence>
          </span>
        </span>
      </m.p>

      <h1 id="gr-title" className="gr-title font-gr-display mt-5 font-extrabold">
        <span className="block overflow-hidden pb-[0.06em]">
          <m.span
            initial={{ transform: "translateY(105%)" }}
            animate={{ transform: ready ? "translateY(0%)" : "translateY(105%)" }}
            transition={{ duration: 0.9, delay: at(0.08), ease: EASE_OUT }}
            className="block"
          >
            {copy.headline}
          </m.span>
        </span>
        <span className="sr-only">{copy.phrases[0]}</span>
        <span aria-hidden className="gr-title-line gr-title-accent block min-h-[1em] pb-[0.08em]">
          <m.span
            initial={{ transform: "translateY(105%)" }}
            animate={{ transform: ready ? "translateY(0%)" : "translateY(105%)" }}
            transition={{ duration: 0.9, delay: at(0.2), ease: EASE_OUT }}
            className="block"
          >
            <AnimatePresence mode="wait" initial={false}>
              <Phrase key={copy.phrases[phrase]} text={copy.phrases[phrase] ?? ""} />
            </AnimatePresence>
          </m.span>
        </span>
      </h1>

      <m.p {...rise(at(0.3), ready)} className="text-gr-ink/65 mt-5 max-w-[27rem] text-[16px] leading-[1.6] sm:text-[17px]">
        {copy.lede}
      </m.p>

      <m.div {...rise(at(0.42), ready)} className="mt-8 grid w-full gap-2.5 sm:flex sm:w-auto sm:flex-wrap sm:items-center sm:gap-3">
        <CtaButton href={copy.primary.href} label={copy.primary.label} hoverLabel={copy.primary.hover} />
        <a href={copy.secondary.href} className="gr-ghost gr-focus group">
          <MapPin aria-hidden className="size-[18px]" />
          {copy.secondary.label}
        </a>
      </m.div>

      <m.p {...rise(at(0.5), ready)} className="text-gr-ink/55 mt-3.5 pl-0.5 text-[13px]">
        {copy.note}
      </m.p>
    </div>
  );
};

// Tela cheia, debaixo da barra flutuante: o painel todo é a cidade, o texto à esquerda e o
// celular ao lado (ou embaixo, no celular de verdade)
const HeroSection = () => {
  const sectionRef = useRef<HTMLElement>(null);
  const copyRef = useRef<HTMLDivElement>(null);
  const reduceMotion = useReducedMotionPref();
  // A intro também roda no celular, então as entradas sempre esperam por ela
  const start = reduceMotion ? 0 : INTRO_AT;

  // No celular o aparelho fica logo abaixo do texto, então a borda de baixo do texto vira variável
  useEffect(() => {
    const section = sectionRef.current;
    const copy = copyRef.current;
    if (!section || !copy) return;
    const measure = () => {
      const bottom = copy.getBoundingClientRect().bottom - section.getBoundingClientRect().top;
      section.style.setProperty("--gr-copy-bottom", `${Math.round(bottom)}px`);
    };
    const observer = new ResizeObserver(measure);
    observer.observe(copy);
    observer.observe(section);
    measure();
    document.fonts?.ready.then(measure);
    return () => observer.disconnect();
  }, []);

  return (
    <section ref={sectionRef} aria-labelledby="gr-title" className="gr-panel bg-gr-panel relative isolate overflow-hidden">
      <CityStage reduceMotion={reduceMotion} start={start} />
      <div className="gr-frame gr-layout pointer-events-none relative">
        <div className="gr-inset w-full">
          <div ref={copyRef} className="gr-container">
            <HeroCopy reduceMotion={reduceMotion} start={start} />
          </div>
        </div>
      </div>
    </section>
  );
};

/**
 * A intro: tela verde com a logo, o nome e um carro andando na estrada tracejada (a barra de
 * carregamento). Depois ela se fecha na tela do celular, se ele estiver visível, ou só some.
 * Toque para pular.
 */
const IntroSplash = () => {
  const { tagline } = useContent();
  const [done, setDone] = useState(false);
  const layerRef = useRef<HTMLDivElement>(null);
  const contentRef = useRef<HTMLDivElement>(null);
  const skip = useReducedMotionPref();

  useEffect(() => {
    const layer = layerRef.current;
    const content = contentRef.current;
    if (!layer || !content || skip) return;

    let cancelled = false;
    let current: { stop: () => void } | null = null;

    const play = async () => {
      await new Promise((resolve) => setTimeout(resolve, SPLASH.hold * 1000));
      if (cancelled) return;

      const screen = layer.parentElement?.querySelector(".gr-screen")?.getBoundingClientRect();
      const width = window.innerWidth;
      const height = window.innerHeight;

      if (screen && screen.bottom < height + 20) {
        const inset = [screen.top, width - screen.right, height - screen.bottom, screen.left];
        const target = `inset(${inset.map((value) => `${Math.round(value)}px`).join(" ")} round ${Math.round(screen.width * 0.13)}px)`;
        animate(content, { transform: ["scale(1)", "scale(0.42)"], opacity: 0 }, { duration: SPLASH.shrink * 0.7, ease: EASE_OUT });
        current = animate(layer, { clipPath: ["inset(0px 0px 0px 0px round 0px)", target] }, { duration: SPLASH.shrink, ease: [0.76, 0, 0.24, 1] });
        await current;
      }
      if (cancelled) return;

      current = animate(layer, { opacity: 0 }, { duration: SPLASH.fade, ease: "easeOut" });
      await current;
      if (!cancelled) setDone(true);
    };

    play();
    return () => {
      cancelled = true;
      current?.stop();
    };
  }, [skip]);

  if (done || skip) return null;

  return (
    <div ref={layerRef} aria-hidden onClick={() => setDone(true)} className="gr-splash fixed inset-0 z-[70] grid place-items-center">
      <div ref={contentRef} className="flex flex-col items-center">
        <m.span
          initial={{ opacity: 0, transform: "scale(0.6) rotate(-12deg)" }}
          animate={{ opacity: 1, transform: "scale(1) rotate(0deg)" }}
          transition={{ type: "spring", stiffness: 240, damping: 16, delay: 0.1 }}
          className="block drop-shadow-[0_18px_24px_oklch(0.2_0.05_165/0.45)]"
        >
          <LogoMark className="size-32" />
        </m.span>
        <m.span
          initial={{ opacity: 0, transform: "translateY(14px)" }}
          animate={{ opacity: 1, transform: "translateY(0px)" }}
          transition={{ duration: 0.6, delay: 0.3, ease: EASE_OUT }}
          className="mt-5 block"
        >
          <Wordmark className="text-[44px] leading-none" />
        </m.span>
        <m.span initial={{ opacity: 0 }} animate={{ opacity: 0.85 }} transition={{ duration: 0.6, delay: 0.5 }} className="mt-3 text-[17px] font-medium">
          {tagline}
        </m.span>
        <span className="gr-splash-road relative mt-12 h-0 w-48">
          <span className="gr-splash-car absolute left-0 top-0">
            <VehicleIcon kind="car" length={30} className="block max-w-none" />
          </span>
        </span>
      </div>
    </div>
  );
};

// Barra de navegação fixa no topo da página, transparente parada e fosca quando rola
const Navbar = () => {
  const { nav } = useContent();
  const [menuOpen, setMenuOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const [hovered, setHovered] = useState<number | null>(null);
  const headerRef = useRef<HTMLElement>(null);

  useEffect(() => {
    const header = headerRef.current;
    const root = header?.closest<HTMLElement>(".gr-root");
    if (!header || !root) return;
    const measure = () => root.style.setProperty("--gr-nav", `${header.getBoundingClientRect().height}px`);
    const handleScroll = () => setScrolled(window.scrollY > 12);
    const observer = new ResizeObserver(measure);
    observer.observe(header);
    measure();
    handleScroll();
    document.fonts?.ready.then(measure);
    window.addEventListener("scroll", handleScroll, { passive: true });
    return () => {
      observer.disconnect();
      window.removeEventListener("scroll", handleScroll);
    };
  }, []);

  useEffect(() => {
    if (!menuOpen) return;
    const desktop = window.matchMedia("(min-width: 1024px)");
    const handleKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") setMenuOpen(false);
    };
    const handleResize = () => {
      if (desktop.matches) setMenuOpen(false);
    };
    window.addEventListener("keydown", handleKey);
    desktop.addEventListener("change", handleResize);
    return () => {
      window.removeEventListener("keydown", handleKey);
      desktop.removeEventListener("change", handleResize);
    };
  }, [menuOpen]);

  return (
    <header ref={headerRef} data-scrolled={scrolled || menuOpen} className="gr-nav gr-frame sticky top-0 z-50">
      <div className="gr-nav-shell">
        <nav aria-label="Principal" className="gr-nav-bar relative flex h-[60px] items-center gap-6 lg:h-[64px]">
          <a href="/" aria-label="FuelFinder, página inicial" className="gr-focus flex items-center gap-2 rounded-md">
            <LogoMark className="size-[34px]" />
            <Wordmark className="text-[21px]" />
          </a>

          <ul onPointerLeave={() => setHovered(null)} className="absolute left-1/2 hidden -translate-x-1/2 items-center gap-0.5 lg:flex">
            {nav.links.map((link, index) => (
              <li key={link.label} className="relative">
                {hovered === index && (
                  <m.span
                    layoutId="gr-nav-hover"
                    aria-hidden
                    transition={{ type: "spring", stiffness: 420, damping: 36 }}
                    className="gr-nav-hover absolute inset-0 rounded-[10px]"
                  />
                )}
                <a
                  href={link.href}
                  onPointerEnter={() => setHovered(index)}
                  onFocus={() => setHovered(index)}
                  onBlur={() => setHovered(null)}
                  className={cn(
                    "gr-focus relative flex items-center rounded-[10px] px-3.5 py-2 text-[14.5px] font-medium transition-colors duration-200",
                    hovered === index ? "text-gr-ink" : "text-gr-ink/70",
                  )}
                >
                  {link.label}
                </a>
              </li>
            ))}
          </ul>

          <div className="ml-auto flex items-center gap-2">
            <a
              href={nav.signIn.href}
              className="gr-focus text-gr-ink/75 hover:text-gr-ink hidden h-11 items-center rounded-[10px] px-4 text-[14.5px] font-medium transition-colors sm:flex"
            >
              {nav.signIn.label}
            </a>
            {/* Invólucro: o .gr-cta define display e ganharia do "hidden" do Tailwind */}
            <span className="hidden sm:inline-flex">
              <CtaButton href={nav.cta.href} label={nav.cta.label} hoverLabel={nav.cta.hover} size="sm" />
            </span>
            <button
              type="button"
              aria-expanded={menuOpen}
              aria-controls={menuOpen ? "gr-menu" : undefined}
              aria-label={menuOpen ? "Fechar menu" : "Abrir menu"}
              onClick={() => setMenuOpen((value) => !value)}
              className="gr-focus border-gr-line text-gr-ink grid size-11 cursor-pointer place-items-center rounded-[12px] border lg:hidden"
            >
              {menuOpen ? <X aria-hidden className="size-5" /> : <Menu aria-hidden className="size-5" />}
            </button>
          </div>
        </nav>
      </div>

      <AnimatePresence>
        {menuOpen && (
          <m.div
            id="gr-menu"
            initial={{ opacity: 0, transform: "translateY(-8px)" }}
            animate={{ opacity: 1, transform: "translateY(0px)" }}
            exit={{ opacity: 0, transform: "translateY(-6px)" }}
            transition={{ duration: 0.24, ease: EASE_OUT }}
            className="gr-menu bg-gr-card absolute inset-x-3 top-[calc(100%+8px)] rounded-[18px] p-2 sm:inset-x-4 lg:hidden"
          >
            <ul className="grid">
              {nav.links.map((link) => (
                <li key={link.label}>
                  <a
                    href={link.href}
                    onClick={() => setMenuOpen(false)}
                    className="gr-focus text-gr-ink hover:bg-gr-panel flex min-h-12 items-center rounded-[12px] px-3 text-[17px] font-medium"
                  >
                    {link.label}
                  </a>
                </li>
              ))}
            </ul>
            <div className="border-gr-line mt-2 grid grid-cols-2 gap-2 border-t pt-2 sm:hidden">
              <a href={nav.signIn.href} className="gr-focus border-gr-line flex h-12 items-center justify-center rounded-[12px] border text-[15px] font-semibold">
                {nav.signIn.label}
              </a>
              <a href={nav.cta.href} className="gr-btn gr-focus w-full">
                {nav.cta.label}
              </a>
            </div>
          </m.div>
        )}
      </AnimatePresence>
    </header>
  );
};

// ---------- CSS do bloco ----------
// Sem @layer: o Tailwind 3 gera CSS sem camadas, e um estilo em camada perderia para o preflight.

const BLOCK_CSS = `
.gr-root { --gr-max: 1280px; --gr-ease: cubic-bezier(0.22, 1, 0.36, 1); --gr-nav: 68px; }
.gr-frame { padding-inline: 12px; }
.gr-inset { padding-inline: 20px; }
@media (min-width: 640px) { .gr-frame { padding-inline: 16px; } .gr-inset { padding-inline: 32px; } }
@media (min-width: 1024px) { .gr-frame { padding-inline: 20px; } .gr-inset { padding-inline: 56px; } }
.gr-root ::selection { background: var(--gr-accent); color: var(--gr-ink); }
.gr-focus:focus-visible { outline: 2px solid color-mix(in srgb, var(--gr-ink) 45%, transparent); outline-offset: 2px; }

.gr-nav { margin-bottom: calc(-1 * var(--gr-nav)); padding-top: 12px; }
.gr-nav-shell { margin-inline: 8px; }
.gr-nav-bar {
  border: 1px solid color-mix(in srgb, var(--gr-ink) 7%, transparent);
  border-radius: 16px;
  padding-inline: 10px 8px;
  background-color: color-mix(in srgb, var(--gr-panel) 72%, transparent);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.7), 0 12px 30px -20px rgba(40, 50, 30, 0.45);
  -webkit-backdrop-filter: blur(16px) saturate(1.2);
  backdrop-filter: blur(16px) saturate(1.2);
  transition: background-color 0.3s, box-shadow 0.3s;
}
.gr-nav[data-scrolled='true'] .gr-nav-bar {
  background-color: color-mix(in srgb, var(--gr-panel) 92%, transparent);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.7), 0 16px 36px -18px rgba(40, 50, 30, 0.5);
}
@media (min-width: 640px) { .gr-nav-shell { margin-inline: 16px; } }
@media (min-width: 1024px) {
  .gr-nav-shell { max-width: calc(var(--gr-max) + 40px); margin-inline: max(36px, (100% - var(--gr-max) - 40px) / 2); }
  .gr-nav-bar { padding-inline: 16px 10px; }
}
.gr-nav-hover { background-color: color-mix(in srgb, var(--gr-ink) 6%, transparent); }
.gr-menu { border: 1px solid var(--gr-line); box-shadow: 0 24px 60px -30px rgba(40, 50, 30, 0.45); }

.gr-btn {
  display: inline-flex; height: 52px; flex-shrink: 0; cursor: pointer; align-items: center; justify-content: center;
  gap: 10px; border-radius: 12px; padding-inline: 26px; background-color: var(--gr-ink); color: #fff;
  font-size: 15.5px; font-weight: 600; white-space: nowrap;
}

.gr-panel {
  min-height: calc(var(--gr-copy-bottom, 600px) + 40px + var(--gr-phone) * 2.07 + 36px);
  border-radius: 0 0 28px 28px;
}
.gr-panel::after {
  position: absolute; inset: 0; z-index: 1; pointer-events: none; content: '';
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='160' height='160'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.9' numOctaves='2' stitchTiles='stitch'/%3E%3CfeColorMatrix values='0 0 0 0 0.3 0 0 0 0 0.3 0 0 0 0 0.22 0 0 0 0.08 0'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E");
}
.gr-layout { padding-top: calc(var(--gr-nav) + 28px); }
@media (min-width: 768px) {
  .gr-panel { height: 100dvh; min-height: 720px; }
  .gr-layout { display: flex; height: 100%; align-items: center; padding-top: calc(var(--gr-nav) * 0.6); }
}
@media (min-width: 1024px) { .gr-panel { min-height: 680px; border-radius: 0 0 40px 40px; } }

/* No celular o tamanho é limitado pela largura, para a frase mais longa caber numa linha */
.gr-title { font-size: min(clamp(2.5rem, 1.2rem + 8vw, 5rem), calc(100cqi / 8.2)); line-height: 0.95; letter-spacing: -0.04em; }
.gr-title-line { white-space: nowrap; }
.gr-title-line .gr-phrase { flex-wrap: nowrap; }
/* O amarelo puro some no papel claro; ganha um contorno escuro, como o "Finder" da logo */
.gr-title-accent { color: var(--gr-accent); -webkit-text-stroke: 0.07em var(--gr-ink); paint-order: stroke fill; }
@media (min-width: 768px) { .gr-title { font-size: min(3.6rem, calc(100cqi / 8.2)); } }
@media (min-width: 1024px) { .gr-title { font-size: min(clamp(3.6rem, 1.8rem + 4.4vw, 6.4rem), 12dvh, calc(100cqi / 8.2)); } }

.gr-container { width: 100%; max-width: var(--gr-max); margin-inline: auto; }
.gr-copy { container-type: inline-size; max-width: 540px; text-shadow: 0 0 18px var(--gr-panel); }
@media (min-width: 768px) { .gr-copy { max-width: calc(100% - var(--gr-phone) - 40px); } }
@media (min-width: 1024px) { .gr-copy { max-width: min(560px, 100% - var(--gr-phone) - 64px); } }
@media (min-width: 1536px) { .gr-copy { max-width: min(640px, 100% - var(--gr-phone) - 64px); } }

@property --gr-reveal { syntax: '<percentage>'; inherits: false; initial-value: 0%; }
.gr-reveal {
  --gr-origin: 50% 74%;
  -webkit-mask-image: radial-gradient(circle at var(--gr-origin), #000 calc(var(--gr-reveal) - 16%), transparent var(--gr-reveal));
  mask-image: radial-gradient(circle at var(--gr-origin), #000 calc(var(--gr-reveal) - 16%), transparent var(--gr-reveal));
}
.gr-plan {
  -webkit-mask-image: linear-gradient(to bottom, transparent 20%, #000 46%);
  mask-image: linear-gradient(to bottom, transparent 20%, #000 46%);
}
@media (min-width: 768px) {
  .gr-reveal { --gr-origin: 76% 50%; }
  .gr-plan {
    -webkit-mask-image: linear-gradient(100deg, rgba(0,0,0,0.12) 18%, rgba(0,0,0,0.35) 34%, #000 56%);
    mask-image: linear-gradient(100deg, rgba(0,0,0,0.12) 18%, rgba(0,0,0,0.35) 34%, #000 56%);
  }
}
.gr-district { color: color-mix(in srgb, var(--gr-ink) 8%, transparent); font-size: clamp(22px, 3.2vw, 54px); letter-spacing: -0.03em; transition: color 0.4s var(--gr-ease); }
.gr-district-on { color: color-mix(in srgb, var(--gr-brand) 45%, transparent); }
.gr-district-hover { color: color-mix(in srgb, var(--gr-ink) 18%, transparent); }

.gr-flag { background-color: var(--gr-card); color: var(--gr-ink); box-shadow: 0 0 0 1px var(--gr-line), 0 14px 28px -16px rgba(40, 50, 30, 0.5); }
.gr-flag-stem { background-color: var(--gr-ink); }
.gr-cursor-ring { border: 1.5px solid color-mix(in srgb, var(--gr-ink) 45%, transparent); background-color: color-mix(in srgb, var(--gr-accent) 18%, transparent); }
.gr-cursor-tag { background-color: var(--gr-ink); color: #fff; }
.gr-phone-glow { inset: 8% -55%; background: radial-gradient(closest-side, color-mix(in srgb, var(--gr-accent) 28%, transparent), transparent); filter: blur(12px); }

.gr-phone-spot { top: calc(var(--gr-copy-bottom, 600px) + 40px); left: calc(50% - var(--gr-phone) / 2); border-radius: calc(var(--gr-phone) * 0.165); }
@media (min-width: 768px) { .gr-phone-spot { top: calc(50% + var(--gr-nav) / 2 - var(--gr-phone) * 1.03); left: auto; right: 40px; } }
@media (min-width: 1024px) { .gr-phone-spot { right: calc((100% - min(100% - 152px, var(--gr-max))) / 2 - 10px); } }
.gr-root { --gr-phone: min(258px, calc(100vw - 96px)); }
@media (min-width: 768px) { .gr-root { --gr-phone: clamp(236px, calc((100dvh - var(--gr-nav) - 140px) * 0.47), 268px); } }
@media (min-width: 1024px) { .gr-root { --gr-phone: clamp(236px, calc((100dvh - var(--gr-nav) - 110px) * 0.47), 300px); } }

.gr-phone {
  width: var(--gr-phone); padding: calc(var(--gr-phone) * 0.026); border-radius: calc(var(--gr-phone) * 0.165);
  background: linear-gradient(150deg, #c9d3cb 0%, #6f7d74 22%, #2c3530 52%, #8f9c93 100%);
  box-shadow: 0 60px 90px -45px rgba(30, 45, 35, 0.5), 0 22px 40px -26px rgba(30, 45, 35, 0.45);
}
.gr-bezel { padding: calc(var(--gr-phone) * 0.022); border-radius: calc(var(--gr-phone) * 0.142); background-color: #0d0e10; }
.gr-screen { container-type: inline-size; aspect-ratio: 0.46; border-radius: calc(var(--gr-phone) * 0.12); background-color: var(--gr-mapBlock); color: var(--gr-ink); isolation: isolate; }
.gr-screen-top { background: linear-gradient(to bottom, var(--gr-card) 34%, color-mix(in srgb, var(--gr-card) 70%, transparent) 70%, transparent); }
.gr-lens-car { filter: drop-shadow(0 2px 3px rgba(20, 22, 27, 0.3)); }
.gr-pin-shadow { background: radial-gradient(closest-side, rgba(20, 22, 27, 0.35), transparent); }
.gr-search { background-color: var(--gr-card); box-shadow: 0 0 0 1px var(--gr-line), 0 10px 20px -14px rgba(20, 22, 27, 0.5); }
.gr-sheet { background-color: var(--gr-card); box-shadow: 0 -12px 24px -18px rgba(20, 22, 27, 0.45); }
.gr-hold { background-color: var(--gr-ink); touch-action: none; }
.gr-avatar { border: 1.5px solid var(--gr-accent); background-color: var(--gr-accentSoft); color: var(--gr-ink); }

/* A intro: o verde da marca com luz no centro, como a intro antiga */
.gr-splash { background: radial-gradient(ellipse at 50% 42%, oklch(0.56 0.1 162), oklch(0.44 0.09 165) 70%); color: #fff; cursor: pointer; }
.gr-splash-road { border-top: 3px dashed color-mix(in srgb, var(--gr-accent) 80%, transparent); }
.gr-splash-car { animation: gr-drive 1.6s cubic-bezier(0.65, 0, 0.35, 1) 0.2s both; }
@keyframes gr-drive { from { left: 0; } to { left: 100%; } }

.gr-ticker {
  background-color: color-mix(in srgb, var(--gr-card) 80%, transparent);
  box-shadow: 0 0 0 1px var(--gr-line), 0 10px 24px -18px rgba(40, 50, 30, 0.5);
  -webkit-backdrop-filter: blur(10px); backdrop-filter: blur(10px);
}
.gr-ticker-tag { background-color: var(--gr-ink); color: #fff; }
.gr-pay-mark { background-color: var(--gr-ink); color: #fff; }
.gr-action { background-color: var(--gr-panel); color: var(--gr-ink); }
.gr-rate { background-color: var(--gr-panel); }

.gr-cta {
  position: relative; isolation: isolate; display: inline-flex; height: 56px; flex-shrink: 0; align-items: center; gap: 14px;
  overflow: hidden; border-radius: 14px; padding: 0 7px 0 22px;
  background: linear-gradient(180deg, color-mix(in srgb, var(--gr-ink) 85%, white) 0%, var(--gr-ink) 100%);
  color: #fff; font-size: 15.5px; font-weight: 600; white-space: nowrap; text-shadow: none;
  box-shadow: inset 0 1px 0 rgba(255,255,255,0.14), 0 1px 2px rgba(20,22,27,0.3), 0 14px 28px -14px rgba(20,22,27,0.55);
  transition: color 0.45s var(--gr-ease), box-shadow 0.3s var(--gr-ease), transform 0.15s var(--gr-ease);
}
.gr-cta:hover { color: var(--gr-ink); box-shadow: inset 0 1px 0 rgba(255,255,255,0.3), 0 1px 2px rgba(20,22,27,0.2), 0 18px 32px -14px color-mix(in srgb, var(--gr-accent) 80%, transparent); }
.gr-cta:active { transform: scale(0.97); }
.gr-cta-fill { position: absolute; inset: 0; z-index: -1; background-color: var(--gr-accent); clip-path: inset(7px 7px 7px calc(100% - 49px) round 10px); transition: clip-path 0.55s var(--gr-ease); }
.gr-cta:hover .gr-cta-fill { clip-path: inset(0 0 0 0 round 14px); }
.gr-cta-tile { display: grid; width: 42px; height: 42px; flex-shrink: 0; place-items: center; color: var(--gr-ink); }
.gr-cta-arrow { width: 18px; height: 18px; transition: transform 0.45s var(--gr-ease); }
.gr-cta:hover .gr-cta-arrow { transform: translate(2px, -2px) rotate(45deg); }
.gr-cta-label { grid-area: 1 / 1; transition: transform 0.45s var(--gr-ease); }
.gr-cta-label-hover { transform: translateY(110%); }
.gr-cta:hover .gr-cta-label-rest { transform: translateY(-110%); }
.gr-cta:hover .gr-cta-label-hover { transform: translateY(0); }
@media (max-width: 639px) { .gr-copy .gr-cta { justify-content: space-between; } .gr-copy .gr-ghost { justify-content: center; } }
.gr-cta-sm { height: 44px; gap: 10px; border-radius: 12px; padding: 0 5px 0 16px; font-size: 14.5px; }
.gr-cta-sm .gr-cta-fill { clip-path: inset(5px 5px 5px calc(100% - 39px) round 8px); }
.gr-cta-sm:hover .gr-cta-fill { clip-path: inset(0 0 0 0 round 12px); }
.gr-cta-sm .gr-cta-tile { width: 34px; height: 34px; }
.gr-cta-sm .gr-cta-arrow { width: 15px; height: 15px; }
.gr-ghost {
  display: inline-flex; height: 56px; align-items: center; gap: 9px; border-radius: 14px; padding: 0 20px 0 18px;
  background-color: color-mix(in srgb, var(--gr-card) 70%, transparent); color: var(--gr-ink); font-size: 15px; font-weight: 600; white-space: nowrap;
  box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--gr-ink) 14%, transparent);
  -webkit-backdrop-filter: blur(8px); backdrop-filter: blur(8px);
  transition: box-shadow 0.25s var(--gr-ease), background-color 0.25s var(--gr-ease), transform 0.15s var(--gr-ease);
}
.gr-ghost:hover { background-color: var(--gr-card); box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--gr-ink) 32%, transparent), 0 12px 24px -16px rgba(40, 50, 30, 0.5); }
.gr-ghost:active { transform: scale(0.97); }

.gr-live-dot { position: relative; width: 8px; height: 8px; border-radius: 999px; background-color: var(--gr-accent); }
.gr-live-dot::after { position: absolute; inset: 0; border-radius: inherit; background-color: var(--gr-accent); content: ''; animation: gr-ping 1.8s var(--gr-ease) infinite; }
@keyframes gr-ping { from { transform: scale(1); opacity: 0.8; } to { transform: scale(2.8); opacity: 0; } }

@media (prefers-reduced-motion: reduce) {
  .gr-cta-fill, .gr-cta-label, .gr-cta-arrow { transition: none; }
  .gr-live-dot::after, .gr-splash-car { animation: none; }
}

/* Utilitários das cores do bloco, escritos à mão porque não vêm do tailwind.config */
.bg-gr-accent\\/10{background-color:color-mix(in oklab, var(--gr-accent) 10%, transparent)}
.bg-gr-accent{background-color:var(--gr-accent)}
.bg-gr-card{background-color:var(--gr-card)}
.bg-gr-ink\\/10{background-color:color-mix(in oklab, var(--gr-ink) 10%, transparent)}
.bg-gr-ink\\/15{background-color:color-mix(in oklab, var(--gr-ink) 15%, transparent)}
.bg-gr-ink{background-color:var(--gr-ink)}
.bg-gr-page{background-color:var(--gr-page)}
.bg-gr-panel{background-color:var(--gr-panel)}
.border-gr-ink{border-color:var(--gr-ink)}
.border-gr-line{border-color:var(--gr-line)}
.fill-gr-accent{fill:var(--gr-accent)}
.font-gr-display,.font-gr-sans{font-family:var(--font-rubik), system-ui, sans-serif}
.hover\\:bg-gr-panel:hover{background-color:var(--gr-panel)}
.hover\\:border-gr-ink\\/30:hover{border-color:color-mix(in oklab, var(--gr-ink) 30%, transparent)}
.hover\\:text-gr-ink:hover{color:var(--gr-ink)}
.text-gr-accent{color:var(--gr-accent)}
.text-gr-grey{color:var(--gr-grey)}
.text-gr-ink\\/25{color:color-mix(in oklab, var(--gr-ink) 25%, transparent)}
.text-gr-ink\\/55{color:color-mix(in oklab, var(--gr-ink) 55%, transparent)}
.text-gr-ink\\/65{color:color-mix(in oklab, var(--gr-ink) 65%, transparent)}
.text-gr-ink\\/70{color:color-mix(in oklab, var(--gr-ink) 70%, transparent)}
.text-gr-ink\\/75{color:color-mix(in oklab, var(--gr-ink) 75%, transparent)}
.text-gr-ink{color:var(--gr-ink)}
`;

const THEME_CSS = `.gr-root{${Object.entries(THEME)
  .map(([role, value]) => `--gr-${role}:${value};`)
  .join("")}color-scheme:light}`;

/**
 * Hero do FuelFinder: um mapa de papel de São Luís com carros andando e um celular que é
 * janela para ele. Toque no mapa para escolher o posto e segure para ir.
 */
export function CityHero({ className, children, ...content }: CityHeroProps) {
  return (
    <HeroContext.Provider value={content}>
      {/* innerHTML: como filho de texto, o React escapa as aspas no servidor e a hidratação não bate */}
      <style dangerouslySetInnerHTML={{ __html: BLOCK_CSS + THEME_CSS }} />
      <LazyMotion features={domMax}>
        <MotionConfig reducedMotion={content.reducedMotion === undefined ? "user" : content.reducedMotion ? "always" : "never"}>
          <div data-slot="city-hero" className={cn("gr-root bg-gr-page font-gr-sans text-gr-ink min-h-dvh w-full antialiased", className)}>
            <IntroSplash />
            <Navbar />
            <main>
              <HeroSection />
              {children}
            </main>
          </div>
        </MotionConfig>
      </LazyMotion>
    </HeroContext.Provider>
  );
}

export default CityHero;
