import { cn } from "@/lib/utils";

const labels = {
  UP: "Online",
  DOWN: "Fora do ar",
  OUT_OF_SERVICE: "Fora de serviço",
  UNKNOWN: "Desconhecido",
} as const;

export type StatusBadgeProps = { status: keyof typeof labels };

export function StatusBadge({ status }: StatusBadgeProps) {
  return (
    <span
      className={cn(
        "inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-medium",
        status === "UP" ? "bg-emerald-50 text-emerald-700" : "bg-red-50 text-red-700",
      )}
    >
      <span
        aria-hidden
        className={cn("size-1.5 rounded-full", status === "UP" ? "bg-emerald-500" : "bg-red-500")}
      />
      {labels[status]}
    </span>
  );
}
