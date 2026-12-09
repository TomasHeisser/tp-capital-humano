"use client";

import { forwardRef, useImperativeHandle, useRef } from "react";
import Combo from "@/components/Combo";
import CampoTexto from "@/components/CampoTexto";
import Grilla from "@/components/Grilla";
import { claseControl } from "@/components/Campo";
import { aNumero } from "@/lib/teclado";
import type { CompetenciaDTO, ItemOpcionDTO, OpcionRespuestaDTO, PreguntaDTO } from "@/lib/tipos";
import { useFactores } from "./useFactores";

/** Lo que se esta cargando, tal cual esta en los controles (los ids como texto, "" = sin elegir). */
export interface ModeloPregunta {
  idCompetencia: string;
  idFactor: string;
  nombre: string;
  enunciado: string;
  descripcion: string;
  idOpcionRespuesta: string;
  /** ponderacion escrita para cada opcion, por id de item */
  ponderaciones: Record<number, string>;
}

export const MODELO_VACIO: ModeloPregunta = {
  idCompetencia: "",
  idFactor: "",
  nombre: "",
  enunciado: "",
  descripcion: "",
  idOpcionRespuesta: "",
  ponderaciones: {},
};

const texto = (n: number | null | undefined) => (n === null || n === undefined ? "" : String(n));

/** PreguntaDTO (de la API o de la IA) -> modelo del formulario. */
export function aModelo(p: PreguntaDTO): ModeloPregunta {
  const ponderaciones: Record<number, string> = {};
  p.ponderaciones.forEach((x) => {
    if (x.ponderacion !== null) ponderaciones[x.idItem] = String(x.ponderacion).replace(".", ",");
  });
  return {
    idCompetencia: texto(p.idCompetencia),
    idFactor: texto(p.idFactor),
    nombre: p.nombre ?? "",
    enunciado: p.enunciado ?? "",
    descripcion: p.descripcion ?? "",
    idOpcionRespuesta: texto(p.idOpcionRespuesta),
    ponderaciones,
  };
}

/** Opciones del conjunto elegido, por orden. */
function itemsDe(opciones: OpcionRespuestaDTO[], idOpcion: string): ItemOpcionDTO[] {
  const o = opciones.find((x) => String(x.id) === idOpcion);
  return o ? [...o.items].sort((a, b) => a.orden - b.orden) : [];
}

/** Modelo -> PreguntaDTO para mandar a la API (las validaciones las hace el gestor). */
export function aDTO(m: ModeloPregunta, opciones: OpcionRespuestaDTO[], id: number | null): PreguntaDTO {
  const numero = (s: string) => (s === "" ? null : Number(s));
  return {
    id,
    idCompetencia: numero(m.idCompetencia),
    idFactor: numero(m.idFactor),
    nombre: m.nombre,
    enunciado: m.enunciado,
    descripcion: m.descripcion || null,
    idOpcionRespuesta: numero(m.idOpcionRespuesta),
    ponderaciones: itemsDe(opciones, m.idOpcionRespuesta).map((i) => ({
      idItem: i.id as number,
      orden: i.orden,
      descripcion: i.descripcion,
      ponderacion: aNumero(m.ponderaciones[i.id as number] ?? ""),
    })),
  };
}

// que textos de error que devuelve el gestor corresponden a cada campo (para marcarlo en rojo y,
// cuando se corrige, sacar sus mensajes del panel)
const PARTES = {
  competencia: ["la Competencia."],
  factor: ["el Factor."],
  nombre: ["Nombre de pregunta", "con el nombre"],
  enunciado: ["la Pregunta", "La Pregunta", "con ese enunciado"],
  descripcion: ["Descripción"],
  opcion: ["Opción de respuesta"],
  ponderaciones: ["onderaci"],
};
type CampoPregunta = keyof typeof PARTES;

// errores de ponderacion que no son de una opcion en particular (suma, faltan todas, sin opcion)
const PONDERACION_GENERAL = ["Ponderación de cada opción", "Las ponderaciones", "Cada ponderación"];
// los de una opcion terminan en "de la opción BUENO." o "de la opción BUENO admite..."
const partesDeLaOpcion = (descripcion: string) => [
  ...PONDERACION_GENERAL,
  `de la opción ${descripcion}.`,
  `de la opción ${descripcion} admite`,
];

function camposConError(errores: string[]) {
  const hay = (campo: CampoPregunta) => errores.some((e) => PARTES[campo].some((p) => e.includes(p)));
  return {
    competencia: hay("competencia"),
    factor: hay("factor"),
    nombre: hay("nombre"),
    enunciado: hay("enunciado"),
    descripcion: hay("descripcion"),
    opcion: hay("opcion"),
  };
}

export interface FormularioPreguntaRef {
  enfocarNombre: () => void;
  enfocarPrimero: () => void;
}

interface Props {
  modelo: ModeloPregunta;
  onCambio: (m: ModeloPregunta) => void;
  competencias: CompetenciaDTO[];
  opciones: OpcionRespuestaDTO[];
  errores: string[];
  /** se llama con los textos de error del campo que el usuario acaba de cambiar */
  onCorregir?: (...partes: string[]) => void;
  /** en la modificacion la competencia y el factor son de solo lectura */
  soloLecturaCompetencia?: boolean;
}

/**
 * Campos de una pregunta (CU021 y CU022): competencia, factor, nombre, pregunta, descripcion,
 * opcion de respuesta y la grilla para ponderar cada opcion. Los factores se cargan al elegir la competencia.
 */
const FormularioPregunta = forwardRef<FormularioPreguntaRef, Props>(function FormularioPregunta(
  { modelo, onCambio, competencias, opciones, errores, onCorregir, soloLecturaCompetencia = false },
  ref,
) {
  const factores = useFactores(modelo.idCompetencia);
  const nombre = useRef<HTMLInputElement & HTMLTextAreaElement>(null);
  const primero = useRef<HTMLDivElement>(null);
  const conError = camposConError(errores);
  const conErrorOpcion = (descripcion: string) =>
    errores.some((e) => partesDeLaOpcion(descripcion).some((p) => e.includes(p)));

  useImperativeHandle(ref, () => ({
    enfocarNombre: () => nombre.current?.focus(),
    enfocarPrimero: () => primero.current?.querySelector<HTMLElement>("select:not(:disabled), input")?.focus(),
  }));


  const cambiar = (parcial: Partial<ModeloPregunta>, ...corregidos: CampoPregunta[]) => {
    onCambio({ ...modelo, ...parcial });
    if (corregidos.length > 0) onCorregir?.(...corregidos.flatMap((c) => PARTES[c]));
  };
  const items = itemsDe(opciones, modelo.idOpcionRespuesta);
  const suma = items.reduce((s, i) => s + (aNumero(modelo.ponderaciones[i.id as number] ?? "") ?? 0), 0);

  return (
    <div ref={primero}>
      <div className="grid gap-x-5 gap-y-3.5 lg:grid-cols-2">
        <Combo
          id="competencia"
          etiqueta="Competencia"
          valor={modelo.idCompetencia}
          onCambio={(v) => cambiar({ idCompetencia: v, idFactor: "" }, "competencia")}
          opciones={competencias.map((c) => ({ valor: String(c.id), texto: c.nombre }))}
          disabled={soloLecturaCompetencia}
          error={conError.competencia}
        />
        <Combo
          id="factor"
          etiqueta="Factor"
          valor={modelo.idFactor}
          onCambio={(v) => cambiar({ idFactor: v }, "factor")}
          opciones={factores.map((f) => ({ valor: String(f.id), texto: f.nombre }))}
          vacio={modelo.idCompetencia ? "Seleccione..." : "Seleccione competencia primero"}
          disabled={soloLecturaCompetencia}
          error={conError.factor}
        />
        <CampoTexto
          ref={nombre}
          id="nombre"
          etiqueta="Nombre de pregunta"
          valor={modelo.nombre}
          onCambio={(v) => cambiar({ nombre: v }, "nombre")}
          maxLength={100}
          mayusculas
          error={conError.nombre}
          className="lg:col-span-2"
        />
        <CampoTexto
          id="enunciado"
          etiqueta="Pregunta"
          valor={modelo.enunciado}
          onCambio={(v) => cambiar({ enunciado: v }, "enunciado")}
          maxLength={500}
          mayusculas
          multilinea
          error={conError.enunciado}
          className="lg:col-span-2"
        />
        <CampoTexto
          id="descripcion"
          etiqueta="Descripción (opcional)"
          valor={modelo.descripcion}
          onCambio={(v) => cambiar({ descripcion: v }, "descripcion")}
          maxLength={500}
          mayusculas
          error={conError.descripcion}
          className="lg:col-span-2"
        />
        <Combo
          id="opcionRespuesta"
          etiqueta="Opción de respuesta"
          valor={modelo.idOpcionRespuesta}
          onCambio={(v) => cambiar({ idOpcionRespuesta: v, ponderaciones: {} }, "opcion", "ponderaciones")}
          opciones={opciones.map((o) => ({ valor: String(o.id), texto: o.nombre }))}
          error={conError.opcion}
          className="lg:col-span-2"
        />
      </div>

      <div className="mt-4">
        <Grilla<ItemOpcionDTO>
          columnas={[
            { titulo: "Orden", valor: (i) => i.orden, clase: "w-24" },
            { titulo: "Descripción", valor: (i) => i.descripcion },
            {
              titulo: "Ponderación",
              clase: "w-40",
              valor: (i) => (
                <input
                  id={`ponderacion-${i.orden}`}
                  aria-label={`Ponderación de ${i.descripcion}`}
                  inputMode="decimal"
                  autoComplete="off"
                  maxLength={6}
                  value={modelo.ponderaciones[i.id as number] ?? ""}
                  aria-invalid={conErrorOpcion(i.descripcion) || undefined}
                  onChange={(e) => {
                    // solo salen los errores de esta opcion y los generales, no los de las otras
                    onCambio({ ...modelo, ponderaciones: { ...modelo.ponderaciones, [i.id as number]: e.target.value.replace(/[^\d.,-]/g, "") } });
                    onCorregir?.(...partesDeLaOpcion(i.descripcion));
                  }}
                  className={`${claseControl(conErrorOpcion(i.descripcion))} h-7!`}
                />
              ),
            },
          ]}
          filas={items}
          clave={(i) => i.id as number}
        />
        <p className="-mt-2 text-right text-[12px] text-muted">
          Suma de ponderaciones: {suma.toLocaleString("es-AR", { maximumFractionDigits: 2 })}
        </p>
      </div>
    </div>
  );
});

export default FormularioPregunta;
