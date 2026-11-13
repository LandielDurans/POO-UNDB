import type { Metadata } from "next";
import { AdminStationList } from "./admin-station-list";

export const metadata: Metadata = { title: "Administrar postos · FuelFinder" };

export default function AdminPostosPage() {
  return <AdminStationList />;
}
