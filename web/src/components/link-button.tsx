import Link from "next/link";
import type { ComponentProps } from "react";

import { buttonVariants } from "@/components/ui/button";
import { cn } from "@/lib/utils";

type LinkButtonProps = ComponentProps<typeof Link> & { variant?: "default" | "outline" };

/** Link com aparência de botão, para navegar. */
export function LinkButton({ variant, className, ...props }: LinkButtonProps) {
  return <Link className={cn(buttonVariants({ variant, size: "lg" }), className)} {...props} />;
}
