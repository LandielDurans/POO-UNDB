import { redirect } from "next/navigation";

// O mapa agora é a tela inicial; links antigos para /mapa continuam funcionando.
export default function MapaPage() {
  redirect("/");
}
