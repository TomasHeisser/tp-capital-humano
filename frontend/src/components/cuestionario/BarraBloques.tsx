/** Barra de progreso del wizard: un tramo por bloque (los respondidos en gris, el actual remarcado). */
export default function BarraBloques({ actual, total }: { actual: number; total: number }) {
  return (
    <ol className="mb-4 grid gap-2.5" style={{ gridTemplateColumns: `repeat(${total}, minmax(0, 1fr))` }} aria-label="Progreso del cuestionario">
      {Array.from({ length: total }, (_, i) => i + 1).map((n) => (
        <li
          key={n}
          aria-current={n === actual ? "step" : undefined}
          className={`flex h-10 min-w-0 items-center justify-center rounded-lg border px-2 text-[13.5px] ${
            n === actual
              ? "border-primary bg-primary-softer font-semibold text-primary"
              : n < actual
                ? "border-borde bg-encabezado text-muted"
                : "border-borde bg-tarjeta text-muted"
          }`}
        >
          <span className="truncate">
            Bloque {n} de {total}
          </span>
        </li>
      ))}
    </ol>
  );
}
