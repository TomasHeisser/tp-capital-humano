"use client";

import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import Boton from "@/components/Boton";
import CampoTexto from "@/components/CampoTexto";
import Combo from "@/components/Combo";
import Dialogo from "@/components/Dialogo";
import Grilla from "@/components/Grilla";
import PanelErrores from "@/components/PanelErrores";
import { useErrores } from "@/lib/useErrores";
import Tarjeta from "@/components/Tarjeta";
import TituloPantalla from "@/components/TituloPantalla";
import { api, ErrorApi } from "@/lib/api";
import { M12 } from "@/lib/mensajes";
import type { CompetenciaDTO, FactorDTO } from "@/lib/tipos";

const VOLVER_A_GESTION = "/factores?repetir=1";

/**
 * PantallaAltaFactor (CU017): al elegir la competencia se cargan sus numeros de orden libres
 * y la lista de factores actuales (el mecanismo para gestionar el orden).
 */
export default function PantallaAltaFactor() {
  const router = useRouter();
  const campoCodigo = useRef<HTMLInputElement & HTMLTextAreaElement>(null);
  const [competencias, setCompetencias] = useState<CompetenciaDTO[]>([]);
  const [codigo, setCodigo] = useState("");
  const [nombre, setNombre] = useState("");
  const [descripcion, setDescripcion] = useState("");
  const [idCompetencia, setIdCompetencia] = useState("");
  const [nroOrden, setNroOrden] = useState("");
  const [libres, setLibres] = useState<number[]>([]);
  const [actuales, setActuales] = useState<FactorDTO[]>([]);
  const { mensaje, setMensaje, errores, setErrores, hay, corregir } = useErrores();
  const [creado, setCreado] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  // paso 1: combo de competencias
  useEffect(() => {
    api.get<CompetenciaDTO[]>("/api/competencias").then(setCompetencias).catch(() => setCompetencias([]));
  }, []);

  // numeros libres y factores actuales de la competencia elegida
  const cargarOrden = useCallback(async (id: string) => {
    setNroOrden("");
    if (!id) {
      setLibres([]);
      setActuales([]);
      return;
    }
    try {
      const [l, f] = await Promise.all([
        api.get<number[]>(`/api/competencias/${id}/ordenes-disponibles`),
        api.get<FactorDTO[]>(`/api/competencias/${id}/factores`),
      ]);
      setLibres(l);
      setActuales(f);
    } catch (e) {
      setErrores(e instanceof ErrorApi ? e.todos : ["No se pudieron cargar los números de orden"]);
    }
  },[setErrores]);

  const elegirCompetencia = (id: string) => {
    setIdCompetencia(id);
    void cargarOrden(id);
  };

  // pasos 2 a 4: el gestor valida todo junto y registra
  const aceptar = async (e: FormEvent) => {
    e.preventDefault();
    if (enviando) return;
    setMensaje(undefined);
    setErrores([]);
    setEnviando(true);
    const datos: FactorDTO = {
      id: null,
      codigo: codigo.trim(),
      nombre: nombre.trim(),
      descripcion: descripcion.trim(),
      nroOrden: nroOrden ? Number(nroOrden) : null,
      idCompetencia: idCompetencia ? Number(idCompetencia) : null,
      nombreCompetencia: null,
    };
    try {
      await api.post<boolean>("/api/factores", datos);
      setCreado(datos.nombre);
    } catch (err) {
      if (err instanceof ErrorApi) {
        setMensaje(err.errores.length > 0 ? err.message : undefined);
        setErrores(err.todos);
        // 2.C: el numero se ocupo mientras tanto; se vuelven a pedir los libres (el elegido se mantiene a la vista)
        if (err.errores.some((x) => x.startsWith("El nro de orden"))) {
          const elegido = nroOrden;
          void cargarOrden(idCompetencia).then(() => setNroOrden(elegido));
        }
        if (err.errores.some((x) => x.startsWith("Ya existe"))) setTimeout(() => campoCodigo.current?.focus(), 0);
      } else {
        setErrores(["No se pudo registrar el factor"]);
      }
      window.scrollTo({ top: 0 });
    } finally {
      setEnviando(false);
    }
  };

  // 5.A: SI blanquea el formulario; NO vuelve a la gestion
  const cargarOtro = () => {
    setCreado(null);
    setCodigo("");
    setNombre("");
    setDescripcion("");
    setIdCompetencia("");
    setNroOrden("");
    setLibres([]);
    setActuales([]);
    setTimeout(() => campoCodigo.current?.focus(), 0);
  };

  // si el elegido ya no esta libre se sigue mostrando, asi se ve cual fallo
  const opcionesOrden = nroOrden && !libres.includes(Number(nroOrden)) ? [Number(nroOrden), ...libres] : libres;

  return (
    <>
      <TituloPantalla titulo="Dar de alta factor" subtitulo="Factores > Alta" />
      <PanelErrores mensaje={mensaje} errores={errores} />
      <Tarjeta>
        <form onSubmit={aceptar} noValidate>
          <div className="grid gap-x-5 gap-y-3.5 lg:grid-cols-2">
            <CampoTexto ref={campoCodigo} id="codigo" etiqueta="Código" valor={codigo} onCambio={(v) => { setCodigo(v); corregir("el Código", "El Código", "con el código"); }} maxLength={20} mayusculas autoFocus error={hay("el Código", "El Código", "con el código")} />
            <CampoTexto id="nombre" etiqueta="Nombre" valor={nombre} onCambio={(v) => { setNombre(v); corregir("el Nombre", "El Nombre", "con el nombre"); }} maxLength={100} mayusculas error={hay("el Nombre", "El Nombre", "con el nombre")} />
            <CampoTexto id="descripcion" etiqueta="Descripción" valor={descripcion} onCambio={(v) => { setDescripcion(v); corregir("la Descripción", "La Descripción"); }} maxLength={500} mayusculas multilinea error={hay("la Descripción", "La Descripción")} className="lg:col-span-2" />
            <Combo
              id="competencia"
              etiqueta="Competencia"
              valor={idCompetencia}
              onCambio={(v) => { elegirCompetencia(v); corregir("la Competencia", "competencia elegida"); }}
              opciones={competencias.map((c) => ({ valor: String(c.id), texto: c.nombre }))}
              error={hay("la Competencia", "competencia elegida")}
            />
            <Combo
              id="nroOrden"
              etiqueta="Nro de orden"
              valor={nroOrden}
              onCambio={(v) => { setNroOrden(v); corregir("Nro de orden", "nro de orden"); }}
              opciones={opcionesOrden.map((n) => ({ valor: String(n), texto: String(n) }))}
              vacio="Seleccione nro libre..."
              disabled={!idCompetencia}
              error={hay("Nro de orden", "nro de orden")}
            />
          </div>

          <h2 className="mt-5 mb-2.5 text-[14px] font-semibold">Orden actual de los factores de la competencia</h2>
          <Grilla<FactorDTO>
            columnas={[
              { titulo: "Nro de orden", valor: (f) => f.nroOrden, clase: "w-[140px]" },
              { titulo: "Factor actual de la competencia", valor: (f) => f.nombre },
            ]}
            filas={actuales}
            clave={(f) => f.id ?? f.codigo}
          />

          <div className="mt-[18px] flex flex-wrap justify-end gap-2.5">
            <Boton type="submit" variante="primario" disabled={enviando}>
              Aceptar
            </Boton>
            <Boton onClick={() => router.push(VOLVER_A_GESTION)}>Cancelar</Boton>
          </div>
        </form>
      </Tarjeta>

      <Dialogo
        abierto={creado !== null}
        titulo="Confirmación"
        botones={[
          { texto: "SI", onClick: cargarOtro, primario: true },
          { texto: "NO", onClick: () => router.push(VOLVER_A_GESTION) },
        ]}
      >
        {M12(creado ?? "")}
      </Dialogo>
    </>
  );
}
