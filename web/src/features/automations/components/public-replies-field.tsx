"use client";

import { Plus, X } from "lucide-react";
import { useRef } from "react";
import { Controller, type Control, type FieldErrors } from "react-hook-form";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

import { MAX_PUBLIC_REPLIES, type AutomationForm } from "../schema";

type PublicRepliesFieldProps = {
  control: Control<AutomationForm>;
  errors: FieldErrors<AutomationForm>["publicReplies"];
};

/** Respostas no comentário: opcionais, até 3. Cada pessoa recebe uma delas, sorteada. */
export function PublicRepliesField({ control, errors }: PublicRepliesFieldProps) {
  const addButton = useRef<HTMLButtonElement>(null);

  return (
    <fieldset
      className="space-y-3 rounded-lg border px-4 py-3"
      aria-describedby="publicReplies-note"
    >
      <legend className="px-1 font-semibold">Responder no comentário</legend>
      <p id="publicReplies-note" className="text-sm text-muted-foreground">
        Opcional. A resposta sai embaixo do comentário só depois que a DM for entregue. Com mais de
        um texto, cada pessoa recebe um deles, sorteado, para as respostas não ficarem iguais.{" "}
        {"{username}"} vira o nome de quem comentou.
      </p>
      <Controller
        control={control}
        name="publicReplies"
        render={({ field }) => {
          const replies = field.value;
          const change = (next: string[]) => field.onChange(next);
          return (
            <div className="space-y-3">
              {replies.map((reply, index) => {
                const error = errors?.[index]?.message;
                const id = `publicReplies-${index}`;
                return (
                  <div key={index} className="space-y-1">
                    <div className="flex gap-2">
                      <Input
                        id={id}
                        ref={index === 0 ? field.ref : undefined}
                        aria-label={`Resposta ${index + 1}`}
                        aria-invalid={error ? true : undefined}
                        aria-describedby={error ? `${id}-error` : undefined}
                        value={reply}
                        maxLength={400}
                        placeholder="Te mandei no direct, {username}!"
                        onChange={(event) =>
                          change(
                            replies.map((text, i) => (i === index ? event.target.value : text)),
                          )
                        }
                        onBlur={field.onBlur}
                      />
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon"
                        aria-label={`Remover resposta ${index + 1}`}
                        onClick={() => {
                          change(replies.filter((_, i) => i !== index));
                          // O botão clicado some: o foco não pode se perder.
                          requestAnimationFrame(() => addButton.current?.focus());
                        }}
                      >
                        <X aria-hidden />
                      </Button>
                    </div>
                    {error && (
                      <p id={`${id}-error`} role="alert" className="text-sm text-destructive">
                        {error}
                      </p>
                    )}
                  </div>
                );
              })}
              {replies.length < MAX_PUBLIC_REPLIES && (
                <Button
                  ref={addButton}
                  type="button"
                  variant="outline"
                  onClick={() => change([...replies, ""])}
                >
                  <Plus aria-hidden />
                  Adicionar resposta
                </Button>
              )}
              {errors?.message && (
                <p role="alert" className="text-sm text-destructive">
                  {errors.message}
                </p>
              )}
            </div>
          );
        }}
      />
    </fieldset>
  );
}
