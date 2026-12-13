import { Check } from "lucide-react";

import { cn } from "@/lib/utils";

import { STEPS } from "../steps";

type FormStepsProps = { current: number; reached: number; onSelect: (step: number) => void };

/** Barra de etapas: as já visitadas podem ser abertas de novo com um clique. */
export function FormSteps({ current, reached, onSelect }: FormStepsProps) {
  const progress = (current / (STEPS.length - 1)) * 100;

  return (
    <nav aria-label="Progresso" className="space-y-3">
      <ol aria-label="Etapas" className="grid grid-cols-4 gap-2">
        {STEPS.map((step, index) => {
          const done = index < current;
          const active = index === current;
          return (
            <li key={step.id} aria-current={active ? "step" : undefined}>
              <button
                type="button"
                disabled={index > reached}
                onClick={() => onSelect(index)}
                className={cn(
                  "group flex w-full items-center gap-2 rounded-md py-1 text-left text-sm outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed",
                  active ? "font-semibold text-foreground" : "text-muted-foreground",
                  !active && index <= reached && "hover:text-foreground",
                )}
              >
                <span
                  aria-hidden
                  className={cn(
                    "flex size-7 shrink-0 items-center justify-center rounded-full border text-xs font-bold tabular-nums transition-colors",
                    done && "border-primary bg-primary text-primary-foreground",
                    active && "border-primary text-primary ring-4 ring-primary/15",
                    !done && !active && "border-input bg-card",
                  )}
                >
                  {done ? <Check className="size-3.5" /> : index + 1}
                </span>
                <span className="sr-only truncate sm:not-sr-only">{step.title}</span>
              </button>
            </li>
          );
        })}
      </ol>
      <div className="h-1 overflow-hidden rounded-full bg-muted" aria-hidden>
        <div
          className="h-full rounded-full bg-primary transition-[width] duration-300 motion-reduce:transition-none"
          style={{ width: `${progress}%` }}
        />
      </div>
    </nav>
  );
}
