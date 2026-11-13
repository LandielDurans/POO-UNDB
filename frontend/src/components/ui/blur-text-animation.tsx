"use client";

import React, { useEffect, useMemo, useRef, useState } from "react";

interface WordData {
  text: string;
  duration: number;
  delay: number;
  blur: number;
  scale?: number;
}

interface BlurTextAnimationProps {
  text?: string;
  words?: WordData[];
  /** Classes do contêiner externo (por padrão ocupa a tela com fundo preto, como no original). */
  className?: string;
  fontSize?: string;
  fontFamily?: string;
  textColor?: string;
  /** Pausa entre uma repetição e outra (só com loop). */
  animationDelay?: number;
  /** Espera antes da primeira entrada (ex.: até a intro sair). */
  startDelay?: number;
  /** false = entra uma vez e fica. */
  loop?: boolean;
}

// Número "aleatório" fixo por posição: igual no servidor e no navegador (evita erro de hidratação).
const seeded = (i: number) => {
  const x = Math.sin(i * 12.9898 + 78.233) * 43758.5453;
  return x - Math.floor(x);
};

// Texto que entra palavra por palavra, saindo do desfoque.
export default function BlurTextAnimation({
  text = "Elegant blur animation that brings your words to life with cinematic transitions.",
  words,
  className = "flex items-center justify-center min-h-screen bg-black",
  fontSize = "text-4xl md:text-5xl lg:text-6xl",
  fontFamily = "font-['Avenir_Next',_'Avenir',_system-ui,_sans-serif] font-light",
  textColor = "text-white",
  animationDelay = 4000,
  startDelay = 200,
  loop = true,
}: BlurTextAnimationProps) {
  const [isAnimating, setIsAnimating] = useState(false);
  const timers = useRef<ReturnType<typeof setTimeout>[]>([]);

  const textWords = useMemo(() => {
    if (words) return words;

    const splitWords = text.split(" ");
    const totalWords = splitWords.length;

    return splitWords.map((word, index) => {
      const progress = index / totalWords;
      const exponentialDelay = Math.pow(progress, 0.8) * 0.5;
      const baseDelay = index * 0.06;
      const microVariation = (seeded(index) - 0.5) * 0.05;

      // Arredondado: servidor e navegador podem diferir na última casa decimal e o React acusa.
      const r = (n: number) => Math.round(n * 1000) / 1000;
      return {
        text: word,
        duration: r(2.2 + Math.cos(index * 0.3) * 0.3),
        delay: r(baseDelay + exponentialDelay + microVariation),
        blur: 12 + Math.floor(seeded(index + 100) * 8),
        scale: r(0.9 + Math.sin(index * 0.2) * 0.05),
      };
    });
  }, [text, words]);

  useEffect(() => {
    const later = (fn: () => void, ms: number) => timers.current.push(setTimeout(fn, ms));

    // Quem pede menos movimento vê o texto pronto, sem animação.
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      setIsAnimating(true);
      return;
    }

    const maxTime = Math.max(...textWords.map((w) => w.delay + w.duration));

    const startAnimation = (wait: number) => {
      later(() => setIsAnimating(true), wait);
      if (!loop) return;
      later(() => {
        setIsAnimating(false);
        later(() => startAnimation(200), animationDelay);
      }, wait + (maxTime + 1) * 1000);
    };

    startAnimation(startDelay);

    const pending = timers.current;
    return () => {
      pending.forEach(clearTimeout);
      timers.current = [];
    };
  }, [textWords, animationDelay, startDelay, loop]);

  return (
    <div className={className}>
      <p className={`${textColor} ${fontSize} ${fontFamily} leading-relaxed tracking-wide`}>
        {textWords.map((word, index) => (
          <span
            key={index}
            className={`inline-block transition-all ${isAnimating ? "opacity-100" : "opacity-0"}`}
            style={{
              transitionDuration: `${word.duration}s`,
              transitionDelay: `${word.delay}s`,
              transitionTimingFunction: "cubic-bezier(0.25, 0.46, 0.45, 0.94)",
              filter: isAnimating ? "blur(0px) brightness(1)" : `blur(${word.blur}px) brightness(0.6)`,
              transform: isAnimating
                ? "translateY(0) scale(1) rotateX(0deg)"
                : `translateY(20px) scale(${word.scale || 1}) rotateX(-15deg)`,
              marginRight: "0.25em",
              willChange: "filter, transform, opacity",
              transformStyle: "preserve-3d",
              backfaceVisibility: "hidden",
            }}
          >
            {word.text}
          </span>
        ))}
      </p>
    </div>
  );
}

export function Component() {
  return <BlurTextAnimation />;
}
