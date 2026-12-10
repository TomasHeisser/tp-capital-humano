"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import BarraSuperior from "@/components/BarraSuperior";
import Boton from "@/components/Boton";
import Dialogo from "@/components/Dialogo";
import PanelErrores from "@/components/PanelErrores";
import PanelInfo from "@/components/PanelInfo";
import RutaProtegida from "@/components/RutaProtegida";
import Tarjeta from "@/components/Tarjeta";
import TituloPantalla from "@/components/TituloPantalla";
import BarraBloques from "@/components/cuestionario/BarraBloques";
import PreguntaBloque from "@/components/cuestionario/PreguntaBloque";
import { api, ErrorApi } from "@/lib/api";
import { borrarSesion } from "@/lib/sesion";
import type { BloqueDTO, CuestionarioDTO, RespuestaDTO, SesionDTO } from "@/lib/tipos";

/** PantallaCuestionario (CU026): la pantalla del candidato, sin menu. */
export default function PaginaCuestionario() {
  return <RutaProtegida rol="CANDIDATO">{(sesion) => <PantallaCuestionario sesion={sesion} />}</RutaProtegida>;
}

// cuantas preguntas del bloque ya tienen respuesta, con una barra de avance
function ContadorBloque({ respondidas, total }: { respondidas: number; total: number }) {
  return (
    <div className="mb-4 flex items-center gap-3 text-[13px] text-muted">
      <span id="contador-bloque" className="flex-none">
        {respondidas} de {total} respondidas en este bloque
      </span>
      <div
        role="progressbar"
        aria-labelledby="contador-bloque"
        aria-valuemin={0}
        aria-valuemax={total}
        aria-valuenow={respondidas}
        className="h-1.5 flex-1 overflow-hidden rounded-full bg-borde"
      >
        <div
          className="h-full rounded-full bg-primary transition-[width] duration-300 motion-reduce:transition-none"
          style={{ width: `${total > 0 ? (respondidas * 100) / total : 0}%` }}
        />
      </div>
    </div>
  );
}

type Vista = { tipo: "cargando" } | { tipo: "instrucciones"; texto: string } | { tipo: "bloque"; bloque: BloqueDTO } | { tipo: "fin" };

// el tamanio de bloque se recuerda (en este navegador) para numerar de corrido aunque reingrese en el ultimo bloque
const claveTamanio = (id: number) => `capitalhumano.tamBloque.${id}`;

function tamanioGuardado(id: number): number {
  try {
    return Number(localStorage.getItem(claveTamanio(id)) ?? 0);
  } catch {
    return 0;
  }
}

function PantallaCuestionario({ sesion }: { sesion: SesionDTO }) {
  const router = useRouter();
  const id = sesion.idCuestionario as number;
  const [vista, setVista] = useState<Vista>({ tipo: "cargando" });
  const [puesto, setPuesto] = useState("");
  const [respuestas, setRespuestas] = useState<Record<number, number>>({});
  // en el 6.A cada renglon de M34 va con el id de su pregunta, para sacarlo cuando se responde
  const [errores, setErrores] = useState<{ mensaje: string; lista: string[]; preguntas?: number[] } | null>(null);
  const [faltantes, setFaltantes] = useState<number[]>([]);
  const [aviso, setAviso] = useState<string | null>(null);
  const [bienvenida, setBienvenida] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);
  const yaIngreso = useRef(false);
  // el estado enviando recien cambia en el render siguiente: con doble clic o dos Enter seguidos las
  // dos llamadas lo ven en false, por eso tambien se marca en un ref que cambia en el momento
  const enCurso = useRef(false);

  const terminar = useCallback(() => {
    borrarSesion();
    router.replace("/login");
  }, [router]);

  const mostrarBloque = (b: BloqueDTO) => {
    if (!b.esUltimo) {
      try {
        localStorage.setItem(claveTamanio(id), String(b.preguntas.length));
      } catch {
        // si no se puede guardar, se numera dentro del bloque
      }
    }
    setRespuestas({});
    setErrores(null);
    setFaltantes([]);
    setBienvenida(null);
    setVista({ tipo: "bloque", bloque: b });
    window.scrollTo({ top: 0 });
  };

  // muestra lo que devolvio el gestor: mensaje de cierre, instrucciones o el bloque pendiente
  const mostrar = useCallback(
    (dto: CuestionarioDTO) => {
      if (dto.nombrePuesto) setPuesto(dto.nombrePuesto);
      if (dto.bloqueActual) {
        mostrarBloque(dto.bloqueActual);
        // 1.C: el mensaje que acompania al bloque es solo un aviso de bienvenida
        setBienvenida(dto.mensaje);
      } else if (dto.mensaje) {
        setVista({ tipo: "fin" });
        setAviso(dto.mensaje);
      } else {
        setVista({ tipo: "instrucciones", texto: dto.instrucciones ?? "" });
      }
    },
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  );

  // cada ingreso cuenta como acceso: el ref evita contarlo dos veces si React monta el efecto de nuevo
  useEffect(() => {
    if (yaIngreso.current) return;
    yaIngreso.current = true;
    api
      .post<CuestionarioDTO>(`/api/cuestionarios/${id}/ingreso`)
      .then(mostrar)
      .catch((e) => {
        setVista({ tipo: "fin" });
        setAviso(e instanceof ErrorApi ? e.message : "No se pudo abrir el cuestionario");
      });
  }, [id, mostrar]);

  // 422: el cuestionario ya cambio por otro lado (otra pestania); al aceptar el aviso vuelve al ingreso
  const yaNoSePuede = (e: unknown) => {
    if (!(e instanceof ErrorApi) || e.status !== 422) return false;
    setVista({ tipo: "fin" });
    setAviso(e.message);
    return true;
  };

  const aceptarInstrucciones = async () => {
    if (enviando || enCurso.current) return;
    enCurso.current = true;
    setEnviando(true);
    try {
      mostrarBloque(await api.post<BloqueDTO>(`/api/cuestionarios/${id}/comienzo`));
    } catch (e) {
      if (!yaNoSePuede(e)) setAviso(e instanceof ErrorApi ? e.message : "No se pudo comenzar el cuestionario");
    } finally {
      enCurso.current = false;
      setEnviando(false);
    }
  };

  const enviarBloque = async (b: BloqueDTO) => {
    if (enviando || enCurso.current) return;
    enCurso.current = true;
    const lista: RespuestaDTO[] = Object.entries(respuestas).map(([idPregunta, idOpcion]) => ({ idPregunta: Number(idPregunta), idOpcion }));
    setEnviando(true);
    try {
      mostrar(await api.post<CuestionarioDTO>(`/api/cuestionarios/${id}/bloques/${b.nroBloque}`, lista));
    } catch (e) {
      if (e instanceof ErrorApi && e.status === 400) {
        // 6.A: se queda en el bloque con lo que ya marco y se resaltan las que faltan. El backend
        // las lista en el orden del bloque, asi que cada renglon se empareja con su pregunta
        const sinResponder = b.preguntas.filter((p) => respuestas[p.idPregunta] === undefined).map((p) => p.idPregunta);
        const emparejadas = sinResponder.length === e.errores.length;
        setErrores({ mensaje: e.message, lista: e.errores, preguntas: emparejadas ? sinResponder : undefined });
        setFaltantes(sinResponder);
        window.scrollTo({ top: 0, behavior: "smooth" });
      } else if (!yaNoSePuede(e)) {
        setAviso(e instanceof ErrorApi ? e.message : "No se pudieron guardar las respuestas");
      }
    } finally {
      enCurso.current = false;
      setEnviando(false);
    }
  };

  // todos los bloques menos el ultimo tienen el mismo tamanio; si nunca se vio uno, se usa el actual
  const primerNumero = (b: BloqueDTO) => {
    const tam = b.esUltimo ? tamanioGuardado(id) || b.preguntas.length : b.preguntas.length;
    return (b.nroBloque - 1) * tam;
  };

  // los renglones de M34 cuyas preguntas ya se respondieron salen de la lista; sin ninguno, no hay panel
  const listaErrores = errores?.preguntas ? errores.lista.filter((_, i) => respuestas[errores.preguntas![i]] === undefined) : (errores?.lista ?? []);
  const hayPanel = errores !== null && (!errores.preguntas || listaErrores.length > 0);

  return (
    <div className="min-h-screen">
      <BarraSuperior titulo="Capit@l Humano – Cuestionario" usuario={`Candidato: ${sesion.nombreUsuario}`} onSalir={terminar} />
      <main className="mx-auto w-full max-w-[880px] px-4 py-6">
        {vista.tipo === "cargando" && <p className="text-muted">Cargando el cuestionario...</p>}

        {vista.tipo === "instrucciones" && (
          <>
            <TituloPantalla titulo="Cuestionario – Instrucciones" subtitulo={puesto} />
            <Tarjeta>
              <h2 className="mb-2 text-[13px] font-semibold uppercase tracking-wide text-muted">Instrucciones</h2>
              <p className="whitespace-pre-line text-[13.5px] leading-relaxed">{vista.texto}</p>
            </Tarjeta>
            <div className="flex justify-end gap-2.5">
              <Boton variante="primario" onClick={aceptarInstrucciones} disabled={enviando} autoFocus>
                Aceptar
              </Boton>
              {/* 2.A: cancela y el cuestionario sigue Activo */}
              <Boton onClick={terminar}>Cancelar</Boton>
            </div>
          </>
        )}

        {vista.tipo === "bloque" && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              enviarBloque(vista.bloque);
            }}
          >
            <TituloPantalla titulo="Cuestionario" subtitulo={puesto} />
            <BarraBloques actual={vista.bloque.nroBloque} total={vista.bloque.totalBloques} />
            {bienvenida && !errores && <PanelInfo>{bienvenida}</PanelInfo>}
            {hayPanel && <PanelErrores mensaje={errores.mensaje} errores={listaErrores} />}
            <ContadorBloque
              respondidas={vista.bloque.preguntas.filter((p) => respuestas[p.idPregunta] !== undefined).length}
              total={vista.bloque.preguntas.length}
            />
            {vista.bloque.preguntas.map((p, i) => (
              <PreguntaBloque
                key={p.idPregunta}
                numero={primerNumero(vista.bloque) + i + 1}
                pregunta={p}
                elegida={respuestas[p.idPregunta]}
                faltante={faltantes.includes(p.idPregunta) && respuestas[p.idPregunta] === undefined}
                onElegir={(idOpcion) => setRespuestas((r) => ({ ...r, [p.idPregunta]: idOpcion }))}
              />
            ))}
            {/* sin boton Anterior: un bloque respondido no se puede volver a ver */}
            <div className="mt-4 flex justify-end">
              <Boton type="submit" variante="primario" disabled={enviando}>
                {vista.bloque.esUltimo ? "Finalizar" : "Siguiente"}
              </Boton>
            </div>
          </form>
        )}

        {vista.tipo === "fin" && <TituloPantalla titulo="Cuestionario" subtitulo={puesto} />}
      </main>

      {/* mensajes M31 a M35: al aceptar termina el caso de uso */}
      <Dialogo
        abierto={aviso !== null}
        titulo="Información"
        botones={[
          {
            texto: "Aceptar",
            primario: true,
            onClick: () => {
              setAviso(null);
              if (vista.tipo === "fin") terminar();
            },
          },
        ]}
      >
        {aviso}
      </Dialogo>
    </div>
  );
}
