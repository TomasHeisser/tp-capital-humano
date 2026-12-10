"use client";

import { useRef, useState, type FormEvent, type KeyboardEvent } from "react";
import { useRouter } from "next/navigation";
import Boton from "@/components/Boton";
import CampoTexto from "@/components/CampoTexto";
import Dialogo from "@/components/Dialogo";
import Grilla from "@/components/Grilla";
import PanelErrores from "@/components/PanelErrores";
import { useErrores } from "@/lib/useErrores";
import Tarjeta from "@/components/Tarjeta";
import TituloPantalla from "@/components/TituloPantalla";
import { api, ErrorApi } from "@/lib/api";
import { M14 } from "@/lib/mensajes";
import type { ItemOpcionDTO, OpcionRespuestaDTO } from "@/lib/tipos";

const VOLVER_A_GESTION = "/opciones-respuesta?repetir=1";

// cada opcion de la lista lleva una clave propia para poder seleccionarla y quitarla
interface Fila extends ItemOpcionDTO {
  clave: number;
}

/**
 * PantallaAltaOpcionRespuesta (CU029): nombre, descripcion y la lista de opciones con su
 * orden de visualizacion. Los controles de orden y repetidas los hace el gestor y vuelven todos juntos.
 */
export default function PantallaAltaOpcionRespuesta() {
  const router = useRouter();
  const campoNombre = useRef<HTMLInputElement & HTMLTextAreaElement>(null);
  const campoOrden = useRef<HTMLInputElement & HTMLTextAreaElement>(null);
  const siguienteClave = useRef(1);
  const [nombre, setNombre] = useState("");
  const [descripcion, setDescripcion] = useState("");
  const [orden, setOrden] = useState("1");
  const [descripcionOpcion, setDescripcionOpcion] = useState("");
  const [filas, setFilas] = useState<Fila[]>([]);
  const [seleccion, setSeleccion] = useState<number | null>(null);
  const { mensaje, setMensaje, errores, setErrores, hay, corregir } = useErrores();
  const [creada, setCreada] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  const mostrarErrores = (lista: string[], titulo?: string) => {
    setMensaje(titulo);
    setErrores(lista);
    window.scrollTo({ top: 0 });
  };

  // boton Agregar opcion: pide los dos datos y deja sugerido el orden siguiente
  const agregar = () => {
    const faltan: string[] = [];
    if (orden.trim() === "") faltan.push("Debe ingresar el Orden de visualización.");
    if (descripcionOpcion.trim() === "") faltan.push("Debe ingresar la Descripción de la opción.");
    if (faltan.length > 0) {
      mostrarErrores(faltan, "No se pudo agregar la opción. Corrija lo siguiente:");
      return;
    }
    const nuevas = [...filas, { clave: siguienteClave.current++, id: null, orden: Number(orden), descripcion: descripcionOpcion.trim() }];
    setFilas(nuevas);
    setOrden(String(Math.max(...nuevas.map((f) => f.orden)) + 1));
    setDescripcionOpcion("");
    // salen los errores de lo que se acaba de agregar (y el del minimo si ya hay 2); los demas quedan
    corregir("Debe ingresar el Orden de visualización.", "Debe ingresar la Descripción de la opción.", ...(nuevas.length >= 2 ? ["al menos 2 opciones"] : []));
    campoOrden.current?.focus();
  };

  // Enter en los campos de la lista agrega la opcion (no manda el formulario)
  const enterAgrega = (e: KeyboardEvent) => {
    if (e.key === "Enter") {
      e.preventDefault();
      agregar();
    }
  };

  const quitar = () => {
    setFilas(filas.filter((f) => f.clave !== seleccion));
    setSeleccion(null);
  };

  // pasos 2 a 4: el gestor valida todo junto y registra
  const aceptar = async (e: FormEvent) => {
    e.preventDefault();
    if (enviando) return;
    setMensaje(undefined);
    setErrores([]);
    setEnviando(true);
    const datos: OpcionRespuestaDTO = {
      id: null,
      nombre: nombre.trim(),
      descripcion: descripcion.trim(),
      items: filas.map(({ id, orden: o, descripcion: d }) => ({ id, orden: o, descripcion: d })),
    };
    try {
      await api.post<boolean>("/api/opciones-respuesta", datos);
      setCreada(datos.nombre);
    } catch (err) {
      if (err instanceof ErrorApi) {
        mostrarErrores(err.todos, err.errores.length > 0 ? err.message : undefined);
        if (err.errores.some((x) => x.startsWith("Ya existe"))) setTimeout(() => campoNombre.current?.focus(), 0);
      } else {
        mostrarErrores(["No se pudo registrar la opción de respuesta"]);
      }
    } finally {
      setEnviando(false);
    }
  };

  // 5.A: SI blanquea el formulario; NO vuelve a la gestion
  const cargarOtra = () => {
    setCreada(null);
    setNombre("");
    setDescripcion("");
    setOrden("1");
    setDescripcionOpcion("");
    setFilas([]);
    setSeleccion(null);
    setTimeout(() => campoNombre.current?.focus(), 0);
  };

  const ordenadas = [...filas].sort((a, b) => a.orden - b.orden);

  return (
    <>
      <TituloPantalla titulo="Dar de alta opción de respuesta" subtitulo="Opciones de respuesta > Alta" />
      <PanelErrores mensaje={mensaje} errores={errores} />
      <Tarjeta>
        <form onSubmit={aceptar} noValidate>
          <div className="grid gap-y-3.5">
            <CampoTexto ref={campoNombre} id="nombre" etiqueta="Nombre" valor={nombre} onCambio={(v) => { setNombre(v); corregir("el Nombre", "El Nombre", "con el nombre"); }} maxLength={100} mayusculas autoFocus error={hay("el Nombre", "El Nombre", "con el nombre")} />
            <CampoTexto id="descripcion" etiqueta="Descripción" valor={descripcion} onCambio={(v) => { setDescripcion(v); corregir("la Descripción.", "La Descripción excede"); }} maxLength={500} mayusculas error={hay("la Descripción.", "La Descripción excede")} />
          </div>

          <h2 className="mt-5 mb-2.5 text-[14px] font-semibold">Lista de opciones</h2>
          <div className="grid gap-x-5 gap-y-3.5 lg:grid-cols-[minmax(0,1fr)_minmax(0,2fr)]" onKeyDown={enterAgrega}>
            <CampoTexto ref={campoOrden} id="orden" etiqueta="Orden de visualización" valor={orden} onCambio={(v) => { setOrden(v); corregir("rden de visualización"); }} maxLength={3} numerico placeholder="1, 2, 3..." error={hay("rden de visualización")} />
            <CampoTexto id="descripcionOpcion" etiqueta="Descripción de la opción" valor={descripcionOpcion} onCambio={(v) => { setDescripcionOpcion(v); corregir("Descripción de la opción", "Descripción de una opción", "está más de una vez"); }} maxLength={100} mayusculas error={hay("Descripción de la opción", "Descripción de una opción", "está más de una vez")} />
          </div>
          <div className="mt-3.5 flex flex-wrap gap-2.5">
            <Boton onClick={agregar}>Agregar opción</Boton>
            <Boton onClick={quitar} disabled={seleccion === null}>
              Quitar seleccionada
            </Boton>
          </div>
          <div className="mt-3.5">
            <Grilla<Fila>
              columnas={[
                { titulo: "Orden", valor: (f) => f.orden, clase: "w-[120px]" },
                { titulo: "Descripción", valor: (f) => f.descripcion },
              ]}
              filas={ordenadas}
              clave={(f) => f.clave}
              seleccion="simple"
              seleccionadas={seleccion === null ? [] : [seleccion]}
              onSeleccion={(k) => setSeleccion((k[0] as number) ?? null)}
            />
          </div>

          <div className="mt-[18px] flex flex-wrap justify-end gap-2.5">
            <Boton type="submit" variante="primario" disabled={enviando}>
              Aceptar
            </Boton>
            <Boton onClick={() => router.push(VOLVER_A_GESTION)}>Cancelar</Boton>
          </div>
        </form>
      </Tarjeta>

      <Dialogo
        abierto={creada !== null}
        titulo="Confirmación"
        botones={[
          { texto: "SI", onClick: cargarOtra, primario: true },
          { texto: "NO", onClick: () => router.push(VOLVER_A_GESTION) },
        ]}
      >
        {M14(creada ?? "")}
      </Dialogo>
    </>
  );
}
