import { ExemploComparacao } from "@/components/exemplo-comparacao";
import { CityHero } from "@/components/ui/city-hero";

const passos = [
  { titulo: "Fala qual é o seu carro", texto: "Quantos km ele faz com um litro." },
  { titulo: "Veja os postos por perto", texto: "Preço do dia e a distância até você." },
  { titulo: "Abasteça onde compensa", texto: "A gente soma o preço da bomba e o caminho até lá." },
];

// A home abre com a intro (logo e carro na estrada) e cai no mapa de São Luís com o celular.
// O resto da página vem embaixo, com a mesma barra de navegação fixa.
export default function HomePage() {
  return (
    <CityHero
      nav={{
        links: [
          { label: "Mapa", href: "/mapa" },
          { label: "Postos", href: "/postos" },
          { label: "Ranking", href: "/ranking" },
          { label: "Favoritos", href: "/favoritos" },
          { label: "Como funciona", href: "#como-funciona" },
        ],
        signIn: { label: "Minha conta", href: "/conta" },
        cta: { label: "Abrir o mapa", hover: "Bora economizar", href: "/mapa" },
      }}
      copy={{
        headline: "Encha o tanque",
        phrases: ["no posto certo.", "perto de você.", "sem pagar caro.", "e gaste menos."],
        phraseEvery: 2.8,
        lede: "Nem sempre o posto mais barato é o que vale a pena. Toque no mapa para escolher um posto e segure o botão do celular para ir até lá.",
        primary: { label: "Ver postos no mapa", hover: "Achar o mais barato", href: "/mapa" },
        secondary: { label: "Buscar por nome", href: "/postos" },
        note: "Grátis · direto no navegador · feito para o celular",
      }}
      live={{ places: ["São Luís", "Renascença", "Cohama", "Ponta d'Areia", "Calhau"], every: 3.2 }}
      tagline="Bora economizar?"
    >
      <div className="mx-auto grid max-w-5xl gap-12 px-4 pb-20 pt-16 lg:grid-cols-[1fr_1fr] lg:items-start">
        <section aria-labelledby="como-funciona" className="scroll-mt-24">
          <div className="lane-line w-24" aria-hidden="true" />
          <h2 id="como-funciona" className="mt-6 font-display text-2xl font-bold text-ink">
            Como funciona
          </h2>
          <ol className="mt-6 grid gap-6">
            {passos.map((passo, i) => (
              <li key={passo.titulo} className="flex gap-4">
                <span className="font-display text-3xl font-extrabold leading-none text-brand">{i + 1}</span>
                <div>
                  <p className="font-semibold text-ink">{passo.titulo}</p>
                  <p className="mt-1 text-sm text-muted">{passo.texto}</p>
                </div>
              </li>
            ))}
          </ol>
        </section>

        <ExemploComparacao />
      </div>
    </CityHero>
  );
}
