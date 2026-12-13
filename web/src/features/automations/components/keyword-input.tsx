"use client";

import { X } from "lucide-react";
import { useState, type KeyboardEvent, type Ref } from "react";

import { Input } from "@/components/ui/input";

type KeywordInputProps = {
  id: string;
  ref?: Ref<HTMLInputElement>;
  value: string[];
  onChange: (keywords: string[]) => void;
  "aria-describedby"?: string;
  "aria-invalid"?: boolean;
};

/** Cada palavra vira uma etiqueta ao apertar Enter, vírgula ou sair do campo. */
export function KeywordInput({ value, onChange, ...input }: KeywordInputProps) {
  const [typed, setTyped] = useState("");

  function add() {
    const added = typed
      .split(",")
      .map((word) => word.trim())
      .filter(Boolean);
    const known = new Set(value.map((word) => word.toLocaleLowerCase("pt-BR")));
    const fresh = added.filter((word) => {
      const key = word.toLocaleLowerCase("pt-BR");
      return known.has(key) ? false : known.add(key);
    });
    if (fresh.length > 0) onChange([...value, ...fresh]);
    setTyped("");
  }

  function onKeyDown(event: KeyboardEvent) {
    if (event.key === "Enter" || event.key === ",") {
      event.preventDefault();
      add();
    } else if (event.key === "Backspace" && typed === "" && value.length > 0) {
      onChange(value.slice(0, -1));
    }
  }

  return (
    <div className="space-y-2">
      <Input
        {...input}
        value={typed}
        placeholder="Ex.: OPERIS"
        autoComplete="off"
        onChange={(event) => setTyped(event.target.value)}
        onKeyDown={onKeyDown}
        onBlur={add}
      />
      {value.length > 0 && (
        <ul className="flex flex-wrap gap-1.5">
          {value.map((word) => (
            <li
              key={word}
              className="flex items-center gap-1 rounded-2xl rounded-bl-sm bg-primary py-1 pr-1.5 pl-3 text-sm font-semibold text-primary-foreground"
            >
              {word.toLocaleUpperCase("pt-BR")}
              <button
                type="button"
                aria-label={`Remover ${word}`}
                onClick={() => onChange(value.filter((other) => other !== word))}
                className="rounded-full p-0.5 outline-none hover:bg-white/20 focus-visible:ring-2 focus-visible:ring-white"
              >
                <X className="size-3.5" aria-hidden />
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
