"use client";

import { useCallback, useEffect, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import Boton from "@/components/Boton";
import CampoTexto from "@/components/CampoTexto";
import Dialogo from "@/components/Dialogo";
import Grilla from "@/components/Grilla";
import PanelErrores from "@/components/PanelErrores";
import Tarjeta from "@/components/Tarjeta";
import TituloPantalla from "@/components/TituloPantalla";
import { api, ErrorApi } from "@/lib/api";
import { M38 } from "@/lib/mensajes";
import type { FactorDTO } from "@/lib/tipos";

// ultimo filtro usado, para repetir la busqueda al volver del alta (vive en la pestania)
const CLAVE_ULTIMA = "capitalhumano.factores.ultimaBusqueda";

interface Filtro {
  competencia: string;
  nombre: string;
}

/**
 * PantallaGestionarFactores (CU016): busqueda por nombre de competencia y/o de factor, ordenada por
 * nombre de factor (sin filtros lista todos), y acceso al alta (CU017). Modificar y Eliminar: M38.
 */
export default function PantallaGestionarFactores() {
  const router = useRouter();
  const [competencia, setCompetencia] = useState("");
  const [nombre, setNombre] = useState("");
  const [factores, setFactores] = useState<FactorDTO[]>([]);
  const [seleccion, setSeleccion] = useState<number | null>(null);
  const [errores, setErrores] = useState<string[]>([]);
  const [buscando, setBuscando] = useState(false);
  const [fueraDeAlcance, setFueraDeAlcance] = useState(false);

  // pasos 3 y 4: buscar y mostrar la grilla
  const buscar = useCallback(async (filtro: Filtro) => {
    setErrores([]);
    setBuscando(true);
    try {
      const filas = await api.get<FactorDTO[]>("/api/factores", { competencia: filtro.competencia, nombre: filtro.nombre });
      sessionStorage.setItem(CLAVE_ULTIMA, JSON.stringify(filtro));
      setFactores(filas);
      setSeleccion(null);
    } catch (e) {
      setErrores(e instanceof ErrorApi ? e.todos : ["No se pudo realizar la búsqueda"]);
    } finally {
      setBuscando(false);
    }
  }, []);

  // al volver del alta con ?repetir=1 se repite la ultima busqueda
  useEffect(() => {
    if (new URLSearchParams(window.location.search).get("repetir") !== "1") return;
    const texto = sessionStorage.getItem(CLAVE_ULTIMA);
    if (!texto) return;
    const t = setTimeout(() => {
      const ultima = JSON.parse(texto) as Filtro;
      setCompetencia(ultima.competencia);
      setNombre(ultima.nombre);
      void buscar(ultima);
      router.replace("/factores");
    }, 0);
    return () => clearTimeout(t);
  }, [buscar, router]);

  const enviar = (e: FormEvent) => {
    e.preventDefault();
    void buscar({ competencia: competencia.trim(), nombre: nombre.trim() });
  };

  return (
    <>
      <TituloPantalla titulo="Gestionar factores" subtitulo="Factores" />
      <PanelErrores busqueda errores={errores} />
      <Tarjeta>
        <form onSubmit={enviar} noValidate>
          <div className="grid gap-x-5 gap-y-3.5 lg:grid-cols-2">
            <CampoTexto id="competencia" etiqueta="Nombre de competencia" valor={competencia} onCambio={setCompetencia} maxLength={100} mayusculas autoFocus />
            <CampoTexto id="nombre" etiqueta="Nombre de factor" valor={nombre} onCambio={setNombre} maxLength={100} mayusculas />
          </div>
          <div className="mt-[18px] flex flex-wrap gap-2.5">
            <Boton type="submit" variante="primario" disabled={buscando}>
              Buscar
            </Boton>
            <Boton onClick={() => router.push("/factores/nuevo")}>Nuevo</Boton>
            <Boton disabled={seleccion === null} onClick={() => setFueraDeAlcance(true)}>
              Modificar
            </Boton>
            <Boton disabled={seleccion === null} onClick={() => setFueraDeAlcance(true)}>
              Eliminar
            </Boton>
            <Boton className="ml-auto" onClick={() => router.push("/principal")}>
              Salir
            </Boton>
          </div>
        </form>
      </Tarjeta>

      <Grilla<FactorDTO>
        columnas={[
          { titulo: "Código de factor", valor: (f) => f.codigo, clase: "w-[20%]" },
          { titulo: "Nombre de factor", valor: (f) => f.nombre },
          { titulo: "Competencia", valor: (f) => f.nombreCompetencia ?? "", clase: "w-[30%]" },
        ]}
        filas={factores}
        clave={(f) => f.id ?? f.codigo}
        seleccion="simple"
        seleccionadas={seleccion === null ? [] : [seleccion]}
        onSeleccion={(k) => setSeleccion((k[0] as number) ?? null)}
      />

      <Dialogo abierto={fueraDeAlcance} titulo="Información" botones={[{ texto: "Aceptar", onClick: () => setFueraDeAlcance(false), primario: true }]}>
        {M38}
      </Dialogo>
    </>
  );
}
