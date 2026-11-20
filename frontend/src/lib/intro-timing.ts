// Tempo total da intro na tela. Precisa bater com o fim da animação "intro-sair" em globals.css
// (começa em 2000ms e dura 400ms). Fica num módulo comum para a home também poder usar
// (constante exportada de arquivo "use client" não chega com o valor no Server Component).
export const INTRO_MS = 2400;
