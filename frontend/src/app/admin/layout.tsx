import { SiteHeader } from "@/components/site-header";
import { AdminGate } from "@/components/admin-gate";

// Toda a área /admin passa pelo AdminGate (só ADMIN / SUPER_ADMIN).
export default function AdminLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="min-h-screen">
      <SiteHeader />
      <main className="mx-auto max-w-3xl px-4 pb-16 pt-8">
        <AdminGate>{children}</AdminGate>
      </main>
    </div>
  );
}
