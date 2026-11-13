"use client";

import { useState, type FormEvent } from "react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field } from "@/components/ui/field";
import type { Station, StationRequest } from "@/types/station";

type Errors = Partial<Record<"name" | "cnpj" | "street" | "city" | "state" | "latitude" | "longitude" | "hours", string>>;

// Formulário de cadastro/edição de posto (admin). Valida o básico aqui;
// CNPJ (dígito verificador) e regras finais ficam com o backend.
export function StationForm({
  initial,
  submitLabel,
  onSubmit,
}: {
  initial?: Station;
  submitLabel: string;
  onSubmit: (data: StationRequest) => Promise<string | null>;
}) {
  const [name, setName] = useState(initial?.name ?? "");
  const [cnpj, setCnpj] = useState(initial?.cnpj ?? "");
  const [brand, setBrand] = useState(initial?.brand ?? "");
  const [street, setStreet] = useState(initial?.address.street ?? "");
  const [city, setCity] = useState(initial?.address.city ?? "São Luís");
  const [state, setState] = useState(initial?.address.state ?? "MA");
  const [lat, setLat] = useState(initial ? String(initial.location.latitude) : "");
  const [lng, setLng] = useState(initial ? String(initial.location.longitude) : "");
  const [alwaysOpen, setAlwaysOpen] = useState(initial?.openingHours.alwaysOpen ?? false);
  const [opensAt, setOpensAt] = useState(initial?.openingHours.opensAt ?? "06:00");
  const [closesAt, setClosesAt] = useState(initial?.openingHours.closesAt ?? "22:00");
  const [errors, setErrors] = useState<Errors>({});
  const [serverError, setServerError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setServerError(null);

    const latitude = Number(lat.replace(",", "."));
    const longitude = Number(lng.replace(",", "."));
    const e: Errors = {};
    if (name.trim().length < 2) e.name = "Nome precisa ter pelo menos 2 caracteres.";
    if (!cnpj.trim()) e.cnpj = "Informe o CNPJ.";
    if (!street.trim()) e.street = "Informe o endereço.";
    if (!city.trim()) e.city = "Informe a cidade.";
    if (!/^[A-Za-z]{2}$/.test(state.trim())) e.state = "UF com 2 letras.";
    if (!lat.trim() || Number.isNaN(latitude) || latitude < -90 || latitude > 90) e.latitude = "Latitude entre -90 e 90.";
    if (!lng.trim() || Number.isNaN(longitude) || longitude < -180 || longitude > 180) e.longitude = "Longitude entre -180 e 180.";
    if (!alwaysOpen && (!opensAt || !closesAt)) e.hours = "Informe abertura e fechamento.";
    setErrors(e);
    if (Object.keys(e).length) return;

    setSaving(true);
    const message = await onSubmit({
      name: name.trim(),
      cnpj: cnpj.trim(),
      brand: brand.trim() || null,
      street: street.trim(),
      city: city.trim(),
      state: state.trim().toUpperCase(),
      latitude,
      longitude,
      openingHours: alwaysOpen
        ? { alwaysOpen: true, opensAt: null, closesAt: null }
        : { alwaysOpen: false, opensAt, closesAt },
    });
    setSaving(false);
    if (message) setServerError(message);
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="flex flex-col gap-4">
      {serverError ? <Alert tone="error" title="Não deu pra salvar">{serverError}</Alert> : null}

      <Field id="name" label="Nome do posto" value={name} onChange={(e) => setName(e.target.value)} error={errors.name} />
      <div className="grid gap-4 sm:grid-cols-2">
        <Field id="cnpj" label="CNPJ" placeholder="11.222.333/0001-81" value={cnpj} onChange={(e) => setCnpj(e.target.value)} error={errors.cnpj} />
        <Field id="brand" label="Bandeira (opcional)" placeholder="Ipiranga, Shell..." value={brand} onChange={(e) => setBrand(e.target.value)} />
      </div>
      <Field id="street" label="Endereço" placeholder="Av. Litorânea, 1000 - Calhau" value={street} onChange={(e) => setStreet(e.target.value)} error={errors.street} />
      <div className="grid grid-cols-[1fr_6rem] gap-4">
        <Field id="city" label="Cidade" value={city} onChange={(e) => setCity(e.target.value)} error={errors.city} />
        <Field id="state" label="UF" maxLength={2} value={state} onChange={(e) => setState(e.target.value)} error={errors.state} />
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field id="lat" label="Latitude" inputMode="decimal" placeholder="-2.4945" value={lat} onChange={(e) => setLat(e.target.value)} error={errors.latitude} />
        <Field id="lng" label="Longitude" inputMode="decimal" placeholder="-44.2470" value={lng} onChange={(e) => setLng(e.target.value)} error={errors.longitude} />
      </div>
      <p className="-mt-2 text-sm text-muted">
        Dica: no Google Maps, clique com o botão direito no posto e copie as coordenadas.
      </p>

      <fieldset className="flex flex-col gap-3 rounded-2xl border border-line p-4">
        <legend className="px-1 text-sm font-semibold text-ink">Horário</legend>
        <label className="flex items-center gap-3 text-ink">
          <input type="checkbox" checked={alwaysOpen} onChange={(e) => setAlwaysOpen(e.target.checked)} className="h-5 w-5 accent-[oklch(var(--brand))]" />
          Aberto 24 horas
        </label>
        {alwaysOpen ? null : (
          <div className="grid grid-cols-2 gap-4">
            <Field id="opensAt" label="Abre às" type="time" value={opensAt} onChange={(e) => setOpensAt(e.target.value)} />
            <Field id="closesAt" label="Fecha às" type="time" value={closesAt} onChange={(e) => setClosesAt(e.target.value)} error={errors.hours} />
          </div>
        )}
      </fieldset>

      <Button type="submit" loading={saving} className="mt-2">{submitLabel}</Button>
    </form>
  );
}
