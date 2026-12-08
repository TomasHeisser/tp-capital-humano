"use client";

import { useEffect, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import Boton from "@/components/Boton";
import Campo, { claseControl } from "@/components/Campo";
import Dialogo from "@/components/Dialogo";
import PanelErrores from "@/components/PanelErrores";
import Tarjeta from "@/components/Tarjeta";
import TituloPantalla from "@/components/TituloPantalla";
import { api, ErrorApi } from "@/lib/api";
import { M03, M04 } from "@/lib/mensajes";
import type { AvanceImportacionDTO, ResultadoImportacionDTO } from "@/lib/tipos";

// el backend acepta archivos de hasta 1 MB (lo que trae Spring por defecto)
const TAMANIO_MAXIMO = 1024 * 1024;

/**
 * PantallaImportarCandidatos (CU006): se elige el .csv con el selector del navegador,
 * se importa mostrando una barra con las filas que van procesadas y al final la estadistica (M03).
 * Mientras importa se puede cancelar: el backend deshace todo y se vuelve a la pantalla principal.
 */
export default function PantallaImportarCandidatos() {
  const router = useRouter();
  const selector = useRef<HTMLInputElement>(null);
  const [archivo, setArchivo] = useState<File | null>(null);
  const [filas, setFilas] = useState(0);
  const [errores, setErrores] = useState<string[]>([]);
  const [importando, setImportando] = useState(false);
  const [avance, setAvance] = useState<AvanceImportacionDTO>({ procesadas: 0, total: 0 });
  const [cancelando, setCancelando] = useState(false);
  const [resultado, setResultado] = useState<ResultadoImportacionDTO | null>(null);
  // id con el que se consulta el avance y se cancela (lo elige la pantalla)
  const idImportacion = useRef<string | null>(null);
  const seCancelo = useRef(false);
  // subida en curso, para poder cortarla
  const subida = useRef<AbortController | null>(null);
  // si el usuario se va a otra pantalla se deja de reintentar el cancelar; si ya habia
  // apretado Cancelar tambien se corta la subida, asi el archivo no llega al backend
  const montada = useRef(true);
  useEffect(() => {
    montada.current = true;
    return () => {
      montada.current = false;
      if (seCancelo.current) subida.current?.abort();
    };
  }, []);

  // mientras importa se pregunta cada 200 ms cuantas filas lleva el backend
  useEffect(() => {
    if (!importando) return;
    const t = setInterval(async () => {
      const id = idImportacion.current;
      if (!id) return;
      try {
        const a = await api.get<AvanceImportacionDTO>(`/api/candidatos/importacion/${id}`);
        setAvance((antes) => (a.procesadas >= antes.procesadas ? a : antes));
      } catch {
        // todavia se esta subiendo el archivo o ya termino: queda lo ultimo que se mostro
      }
    }, 200);
    return () => clearInterval(t);
  }, [importando]);

  // pasos 2 y 3: el actor elige el archivo; se cuentan las filas para mostrar el avance
  const elegir = async (f: File | undefined) => {
    setErrores([]);
    if (!f) return;
    setArchivo(f);
    const texto = await f.slice(0, TAMANIO_MAXIMO).text().catch(() => "");
    setFilas(Math.max(0, texto.split(/\r?\n/).filter((l) => l.trim() !== "").length - 1));
  };

  // paso 4: importar
  const importar = async () => {
    if (!archivo || importando) return;
    setErrores([]);
    if (archivo.size > TAMANIO_MAXIMO) {
      setErrores([`El archivo supera el tamaño máximo permitido (1 MB).`]);
      return;
    }
    const id = crypto.randomUUID();
    idImportacion.current = id;
    seCancelo.current = false;
    setAvance({ procesadas: 0, total: filas });
    setImportando(true);
    const inicio = Date.now();
    subida.current = new AbortController();
    try {
      const r = await api.subir<ResultadoImportacionDTO>(`/api/candidatos/importacion?id=${id}`, "archivo", archivo, subida.current.signal);
      // que la barra se llegue a ver aunque la importacion sea instantanea
      await new Promise((ok) => setTimeout(ok, Math.max(0, 700 - (Date.now() - inicio))));
      setAvance((a) => ({ procesadas: a.total, total: a.total }));
      // si el cancelar llego tarde (ya estaba todo guardado) igual se muestra lo que se importo
      setResultado(r);
    } catch (e) {
      if (seCancelo.current) {
        router.push("/principal");
        return;
      }
      setErrores(e instanceof ErrorApi ? e.todos : ["No se pudo importar el archivo"]);
    } finally {
      subida.current = null;
      idImportacion.current = null;
      setImportando(false);
      setCancelando(false);
    }
  };

  // Cancelar: si no esta importando vuelve a la principal; si esta importando le avisa al backend,
  // que corta en la fila siguiente y deshace todo (cuando contesta, importar() vuelve a la principal)
  const cancelar = async () => {
    const id = idImportacion.current;
    if (!importando || !id) {
      router.push("/principal");
      return;
    }
    seCancelo.current = true;
    setCancelando(true);
    // si el archivo todavia se esta subiendo el backend contesta false: se vuelve a pedir hasta que
    // arranque (y se corta), hasta que el POST termine (bien o con error) o hasta salir de la pantalla
    while (montada.current && idImportacion.current === id) {
      const cancelo = await api.del<boolean>(`/api/candidatos/importacion/${id}`).catch(() => false);
      if (cancelo) return;
      await new Promise((ok) => setTimeout(ok, 200));
    }
  };

  // la primera oracion de M03 y abajo la estadistica, renglon por renglon como en el wireframe
  const mensaje = resultado ? M03(resultado.creados, resultado.actualizados, resultado.eliminados, resultado.filasConError.length) : "";
  const porcentaje = avance.total > 0 ? (avance.procesadas * 100) / avance.total : 0;

  return (
    <>
      <TituloPantalla titulo="Importar candidatos" subtitulo="Candidatos > Importar" />
      <PanelErrores mensaje={errores.length > 0 ? M04 : undefined} errores={errores} />
      <Tarjeta>
        <p className="mb-3.5 text-[12.5px] text-muted">
          Archivo .csv separado por &quot;;&quot; con encabezado: Nro candidato; Apellido; Nombre; Nro documento; Tipo documento; Fecha de nacimiento
          (aaaa-mm-dd); Género (H/M); Nacionalidad; Email; Escolaridad; Eliminado (True/False)
        </p>
        <Campo etiqueta="Archivo a importar" htmlFor="archivo">
          <input
            id="archivo"
            type="text"
            readOnly
            value={archivo?.name ?? ""}
            placeholder="Ningún archivo seleccionado"
            onClick={() => selector.current?.click()}
            onKeyDown={(e) => e.key === "Enter" && selector.current?.click()}
            aria-invalid={errores.length > 0 || undefined}
            className={`${claseControl(errores.length > 0)} cursor-pointer`}
          />
        </Campo>
        <input
          ref={selector}
          type="file"
          accept=".csv,text/csv"
          className="hidden"
          data-testid="selector-archivo"
          onChange={(e) => {
            void elegir(e.target.files?.[0]);
            e.target.value = "";
          }}
        />
        <div className="mt-[18px] flex flex-wrap gap-2.5">
          <Boton onClick={() => selector.current?.click()} disabled={importando}>
            Seleccionar archivo...
          </Boton>
          <Boton variante="primario" className="ml-auto" onClick={importar} disabled={!archivo || importando}>
            Importar
          </Boton>
          <Boton onClick={cancelar} disabled={cancelando}>
            Cancelar
          </Boton>
        </div>

        {importando && (
          <div className="mt-5" role="status" aria-live="polite">
            <p className="mb-2 text-[13px] font-semibold">{cancelando ? "Cancelando la importación..." : "Importando candidatos..."}</p>
            <div
              className="h-2.5 overflow-hidden rounded-full bg-encabezado"
              role="progressbar"
              aria-valuemin={0}
              aria-valuemax={100}
              aria-valuenow={Math.round(porcentaje)}
            >
              <div className="h-full rounded-full bg-primary transition-[width] duration-150" style={{ width: `${porcentaje}%` }} />
            </div>
            <p className="mt-1.5 text-[12px] text-muted">
              Procesadas {avance.procesadas} de {avance.total} {avance.total === 1 ? "fila" : "filas"}
            </p>
          </div>
        )}
      </Tarjeta>

      <Dialogo
        abierto={resultado !== null}
        titulo="Importación finalizada"
        botones={[{ texto: "Aceptar", onClick: () => router.push("/principal"), primario: true }]}
      >
        <p>{mensaje.slice(0, mensaje.indexOf(". ") + 1)}</p>
        {resultado && (
          <div className="mt-3" data-testid="estadistica">
            <p>Cantidad de candidatos creados: {resultado.creados}</p>
            <p>Cantidad de candidatos actualizados: {resultado.actualizados}</p>
            <p>Cantidad de candidatos eliminados: {resultado.eliminados}</p>
            <p>Filas con error (no importadas): {resultado.filasConError.length}</p>
            {resultado.filasConError.length > 0 && (
              <ul className="max-h-48 overflow-y-auto pl-4 text-[13px] text-danger-texto">
                {resultado.filasConError.map((f) => (
                  <li key={f}>- {f}</li>
                ))}
              </ul>
            )}
          </div>
        )}
      </Dialogo>
    </>
  );
}
