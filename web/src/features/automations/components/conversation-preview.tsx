"use client";

import { useDeferredValue, useEffect, useState } from "react";

import { cn } from "@/lib/utils";

import { useDmPreview, type DmPreviewInput } from "../hooks";

type ConversationPreviewProps = {
  account?: string;
  keyword?: string;
  reply?: string;
  message: DmPreviewInput;
};

/** A conversa como a pessoa vai ver: o comentário dela, a resposta pública e a DM. */
export function ConversationPreview({
  account,
  keyword,
  reply,
  message,
}: ConversationPreviewProps) {
  const { data, isError } = useDmPreview(useDebounced(message));
  const tooLong = data !== undefined && data.bytes > data.maxBytes;

  return (
    <section aria-labelledby="previa" className="rounded-xl bg-[#00072d] p-5 text-[#eef2ff]">
      <h2 id="previa" className="font-semibold">
        Como a pessoa vai ver
      </h2>

      <div className="mt-5 space-y-4 text-sm">
        <div>
          <p className="mb-1 text-[#aab4d6]">No post</p>
          <p>
            <b>maria</b> {keyword ? keyword.toLocaleUpperCase("pt-BR") : "a palavra-chave"}
          </p>
          <p className="mt-2 border-l border-[#3a4a85] pl-4">
            <b>{account ?? "sua conta"}</b> {reply || "a sua resposta pública"}
          </p>
        </div>

        <div>
          <p className="mb-1 text-[#aab4d6]">No direct</p>
          <p
            data-testid="dm"
            className="rounded-2xl rounded-bl-sm bg-[#1f2a5c] px-4 py-3 leading-relaxed [overflow-wrap:anywhere] whitespace-pre-wrap"
          >
            {data?.text || "O texto da DM aparece aqui."}
          </p>
        </div>
      </div>

      <p
        aria-live="polite"
        className={cn("mt-4 text-sm text-[#aab4d6]", tooLong && "font-semibold text-[#ffb4a8]")}
      >
        {isError
          ? "Não foi possível atualizar a prévia."
          : data &&
            (tooLong
              ? `Passou do limite do Instagram em ${data.bytes - data.maxBytes} bytes. Encurte o texto ou o link.`
              : `${data.bytes} de ${data.maxBytes} bytes. Acentos contam 2 e emojis contam 4 ou mais.`)}
      </p>
    </section>
  );
}

/** Espera a digitação parar antes de pedir a prévia à API. */
function useDebounced(input: DmPreviewInput) {
  const serialized = useDeferredValue(JSON.stringify(input));
  const [settled, setSettled] = useState(serialized);

  useEffect(() => {
    const timer = setTimeout(() => setSettled(serialized), 300);
    return () => clearTimeout(timer);
  }, [serialized]);

  return JSON.parse(settled) as DmPreviewInput;
}
