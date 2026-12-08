"use client";

import { useRef, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import Boton from "@/components/Boton";
import CampoTexto from "@/components/CampoTexto";
import Dialogo from "@/components/Dialogo";
import PanelErrores from "@/components/PanelErrores";
import Tarjeta from "@/components/Tarjeta";
import TituloPantalla from "@/components/TituloPantalla";
import { api, ErrorApi } from "@/lib/api";
import { M11 } from "@/lib/mensajes";
import type { CompetenciaDTO } from "@/lib/tipos";

const VOLVER_A_GESTION = "/competencias?repetir=1";

/** PantallaAltaCompetencia (CU013): codigo, nombre y descripcion; "¿Desea cargar otra?" al terminar. */
export default function PantallaAltaCompetencia() {
  const router = useRouter();
  const campoCodigo = useRef<HTMLInputElement & HTMLTextAreaElement>(null);
  const [codigo, setCodigo] = useState("");
  const [nombre, setNombre] = useState("");
  const [descripcion, setDescripcion] = useState("");
  const [mensaje, setMensaje] = useState<string | undefined>();
  const [errores, setErrores] = useState<string[]>([]);
  const [creada, setCreada] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  // pasos 2 a 4: el gestor valida todo junto y registra
  const aceptar = async (e: FormEvent) => {
    e.preventDefault();
    if (enviando) return;
    setMensaje(undefined);
    setErrores([]);
    setEnviando(true);
    const datos: CompetenciaDTO = { id: null, codigo: codigo.trim(), nombre: nombre.trim(), descripcion: descripcion.trim() };
    try {
      await api.post<boolean>("/api/competencias", datos);
      setCreada(datos.nombre);
    } catch (err) {
      if (err instanceof ErrorApi) {
        setMensaje(err.errores.length > 0 ? err.message : undefined);
        setErrores(err.todos);
        if (err.errores.some((x) => x.startsWith("Ya existe"))) setTimeout(() => campoCodigo.current?.focus(), 0);
      } else {
        setErrores(["No se pudo registrar la competencia"]);
      }
    } finally {
      setEnviando(false);
    }
  };

  // 5.A: SI blanquea el formulario; NO vuelve a la gestion
  const cargarOtra = () => {
    setCreada(null);
    setCodigo("");
    setNombre("");
    setDescripcion("");
    setTimeout(() => campoCodigo.current?.focus(), 0);
  };

  const hay = (...partes: string[]) => errores.some((x) => partes.some((p) => x.includes(p)));

  return (
    <>
      <TituloPantalla titulo="Dar de alta competencia" subtitulo="Competencias > Alta" />
      <PanelErrores mensaje={mensaje} errores={errores} />
      <Tarjeta>
        <form onSubmit={aceptar} noValidate>
          <div className="grid gap-y-3.5">
            <CampoTexto ref={campoCodigo} id="codigo" etiqueta="Código" valor={codigo} onCambio={setCodigo} maxLength={20} mayusculas autoFocus error={hay("el Código", "El Código", "con el código")} />
            <CampoTexto id="nombre" etiqueta="Nombre" valor={nombre} onCambio={setNombre} maxLength={100} mayusculas error={hay("el Nombre", "El Nombre", "con el nombre")} />
            <CampoTexto id="descripcion" etiqueta="Descripción" valor={descripcion} onCambio={setDescripcion} maxLength={500} mayusculas multilinea error={hay("la Descripción", "La Descripción")} />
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
        {M11(creada ?? "")}
      </Dialogo>
    </>
  );
}
