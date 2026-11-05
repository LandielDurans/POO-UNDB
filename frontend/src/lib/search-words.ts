// Palavras que aparecem em quase todo nome de posto e não ajudam a achar nada.
const STOP_WORDS = new Set([
  "posto",
  "postos",
  "auto",
  "de",
  "da",
  "do",
  "das",
  "dos",
  "e",
  "em",
  "na",
  "no",
  "rua",
  "av",
  "avenida",
]);

// "posto natureza calhau" vira ["natureza", "calhau"]: cada uma vira uma busca separada
// quando a frase inteira não acha nada.
export function relevantWords(query: string): string[] {
  const words = query
    .toLowerCase()
    .split(/[\s,.;-]+/)
    .filter((word) => word.length >= 3 && !STOP_WORDS.has(word));
  return Array.from(new Set(words)).slice(0, 4);
}
