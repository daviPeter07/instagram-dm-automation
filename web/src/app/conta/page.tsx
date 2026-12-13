import type { Metadata } from "next";
import { Suspense } from "react";

import { AccountScreen } from "@/features/account/components/account-screen";

export const metadata: Metadata = { title: "Conta" };

export default function AccountPage() {
  return (
    <Suspense>
      <AccountScreen />
    </Suspense>
  );
}
