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
import type { FiltroPuestoDTO, PuestoDTO } from "@/lib/tipos";

// ultimo filtro usado, para repetir la busqueda al volver del alta (vive en la pestania)
const CLAVE_ULTIMA = "capitalhumano.puestos.ultimaBusqueda";

/**
 * PantallaGestionarPuestos (CU008): busqueda con al menos un criterio y acceso al alta (CU009).
 * Modificar (CU010) y Eliminar (CU011) estan fuera del alcance de esta version (M38).
 */
export default function PantallaGestionarPuestos() {
  const router = useRouter();
  const [codigo, setCodigo] = useState("");
  const [nombre, setNombre] = useState("");
  const [empresa, setEmpresa] = useState("");
  const [puestos, setPuestos] = useState<PuestoDTO[]>([]);
  const [seleccion, setSeleccion] = useState<number | null>(null);
  const [errores, setErrores] = useState<string[]>([]);
  const [buscando, setBuscando] = useState(false);
  const [fueraDeAlcance, setFueraDeAlcance] = useState(false);

  // pasos 3 y 4: buscar y mostrar la grilla
  const buscar = useCallback(async (filtro: FiltroPuestoDTO) => {
    setErrores([]);
    setBuscando(true);
    try {
      const filas = await api.get<PuestoDTO[]>("/api/puestos", { codigo: filtro.codigo, nombre: filtro.nombre, empresa: filtro.empresa });
      sessionStorage.setItem(CLAVE_ULTIMA, JSON.stringify(filtro));
      setPuestos(filas);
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
      const ultima = JSON.parse(texto) as FiltroPuestoDTO;
      setCodigo(ultima.codigo ?? "");
      setNombre(ultima.nombre ?? "");
      setEmpresa(ultima.empresa ?? "");
      void buscar(ultima);
      router.replace("/puestos");
    }, 0);
    return () => clearTimeout(t);
  }, [buscar, router]);

  const enviar = (e: FormEvent) => {
    e.preventDefault();
    void buscar({ codigo: codigo.trim(), nombre: nombre.trim(), empresa: empresa.trim() });
  };

  return (
    <>
      <TituloPantalla titulo="Gestionar puestos" subtitulo="Puestos" />
      <PanelErrores busqueda errores={errores} />
      <Tarjeta>
        <form onSubmit={enviar} noValidate>
          <div className="grid gap-x-5 gap-y-3.5 lg:grid-cols-2">
            <CampoTexto id="codigo" etiqueta="Código" valor={codigo} onCambio={setCodigo} maxLength={20} mayusculas autoFocus />
            <CampoTexto id="nombre" etiqueta="Nombre del puesto" valor={nombre} onCambio={setNombre} maxLength={100} mayusculas />
            <CampoTexto id="empresa" etiqueta="Empresa" valor={empresa} onCambio={setEmpresa} maxLength={100} mayusculas className="lg:col-span-2" />
          </div>
          <div className="mt-[18px] flex flex-wrap gap-2.5">
            <Boton type="submit" variante="primario" disabled={buscando}>
              Buscar
            </Boton>
            <Boton onClick={() => router.push("/puestos/nuevo")}>Nuevo</Boton>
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

      <Grilla<PuestoDTO>
        columnas={[
          { titulo: "Código", valor: (p) => p.codigo, clase: "w-[18%]" },
          { titulo: "Nombre del puesto", valor: (p) => p.nombre },
          { titulo: "Empresa", valor: (p) => p.empresa, clase: "w-[30%]" },
        ]}
        filas={puestos}
        clave={(p) => p.id}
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
