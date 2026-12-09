"use client";

import { useCallback, useEffect, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import Boton from "@/components/Boton";
import CampoTexto from "@/components/CampoTexto";
import Dialogo from "@/components/Dialogo";
import Etiqueta from "@/components/Etiqueta";
import Grilla from "@/components/Grilla";
import PanelErrores from "@/components/PanelErrores";
import Tarjeta from "@/components/Tarjeta";
import TituloPantalla from "@/components/TituloPantalla";
import { api, ErrorApi } from "@/lib/api";
import { M38 } from "@/lib/mensajes";
import type { OpcionRespuestaDTO } from "@/lib/tipos";

// ultimo nombre buscado, para repetir la busqueda al volver del alta (vive en la pestania)
const CLAVE_ULTIMA = "capitalhumano.opciones.ultimaBusqueda";

/**
 * PantallaGestionarOpcionesRespuesta (CU024): busqueda por nombre (sin nombre lista todas)
 * y acceso al alta (CU029). Modificar y Eliminar estan fuera del alcance (M38).
 */
export default function PantallaGestionarOpcionesRespuesta() {
  const router = useRouter();
  const [nombre, setNombre] = useState("");
  const [opciones, setOpciones] = useState<OpcionRespuestaDTO[]>([]);
  const [seleccion, setSeleccion] = useState<number | null>(null);
  const [errores, setErrores] = useState<string[]>([]);
  const [buscando, setBuscando] = useState(false);
  const [fueraDeAlcance, setFueraDeAlcance] = useState(false);

  // pasos 3 y 4: buscar y mostrar la grilla
  const buscar = useCallback(async (texto: string) => {
    setErrores([]);
    setBuscando(true);
    try {
      const filas = await api.get<OpcionRespuestaDTO[]>("/api/opciones-respuesta", { nombre: texto });
      sessionStorage.setItem(CLAVE_ULTIMA, texto);
      setOpciones(filas);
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
    const ultima = sessionStorage.getItem(CLAVE_ULTIMA);
    if (ultima === null) return;
    const t = setTimeout(() => {
      setNombre(ultima);
      void buscar(ultima);
      router.replace("/opciones-respuesta");
    }, 0);
    return () => clearTimeout(t);
  }, [buscar, router]);

  const enviar = (e: FormEvent) => {
    e.preventDefault();
    void buscar(nombre.trim());
  };

  return (
    <>
      <TituloPantalla titulo="Gestionar opciones de respuesta" subtitulo="Opciones de respuesta" />
      <PanelErrores busqueda errores={errores} />
      <Tarjeta>
        <form onSubmit={enviar} noValidate>
          <CampoTexto id="nombre" etiqueta="Nombre de la opción de respuesta" valor={nombre} onCambio={setNombre} maxLength={100} mayusculas autoFocus />
          <div className="mt-[18px] flex flex-wrap gap-2.5">
            <Boton type="submit" variante="primario" disabled={buscando}>
              Buscar
            </Boton>
            <Boton onClick={() => router.push("/opciones-respuesta/nueva")}>Nuevo</Boton>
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

      <Grilla<OpcionRespuestaDTO>
        columnas={[
          { titulo: "Nombre", valor: (o) => <Etiqueta>{o.nombre}</Etiqueta>, clase: "w-[34%]" },
          { titulo: "Descripción", valor: (o) => o.descripcion ?? "" },
        ]}
        filas={opciones}
        clave={(o) => o.id ?? o.nombre}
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
