"use client";

import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from "react";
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
import { M10 } from "@/lib/mensajes";
import { aNumero } from "@/lib/teclado";
import type { CompetenciaDTO, CompetenciaRequeridaDTO, EmpresaDTO, PuestoAltaDTO } from "@/lib/tipos";

const VOLVER_A_GESTION = "/puestos?repetir=1";

// cada caracteristica lleva una clave propia para poder seleccionarla y quitarla
interface Fila extends CompetenciaRequeridaDTO {
  clave: number;
}

const ponderacion = (n: number) => n.toLocaleString("es-AR", { maximumFractionDigits: 2 });

/**
 * PantallaAltaPuesto (CU009): datos del puesto, empresa y las caracteristicas (competencias con su
 * ponderacion minima). Las repetidas y los rangos los controla el gestor y vuelven todos juntos.
 */
export default function PantallaAltaPuesto() {
  const router = useRouter();
  const campoCodigo = useRef<HTMLInputElement & HTMLTextAreaElement>(null);
  const siguienteClave = useRef(1);
  const [empresas, setEmpresas] = useState<EmpresaDTO[]>([]);
  const [competencias, setCompetencias] = useState<CompetenciaDTO[]>([]);
  const [codigo, setCodigo] = useState("");
  const [nombre, setNombre] = useState("");
  const [descripcion, setDescripcion] = useState("");
  const [idEmpresa, setIdEmpresa] = useState("");
  const [idCompetencia, setIdCompetencia] = useState("");
  const [textoPonderacion, setTextoPonderacion] = useState("");
  const [filas, setFilas] = useState<Fila[]>([]);
  const [seleccion, setSeleccion] = useState<number | null>(null);
  const { mensaje, setMensaje, errores, setErrores, hay, corregir } = useErrores();
  const [creado, setCreado] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  // paso 1: combos de empresas y competencias
  useEffect(() => {
    api.get<EmpresaDTO[]>("/api/empresas").then(setEmpresas).catch(() => setEmpresas([]));
    api.get<CompetenciaDTO[]>("/api/competencias").then(setCompetencias).catch(() => setCompetencias([]));
  }, []);

  const mostrarErrores = (lista: string[], titulo?: string) => {
    setMensaje(titulo);
    setErrores(lista);
    window.scrollTo({ top: 0 });
  };

  // boton Agregar competencia: pide la competencia y una ponderacion numerica
  const agregar = () => {
    const faltan: string[] = [];
    const valor = aNumero(textoPonderacion);
    if (!idCompetencia) faltan.push("Debe seleccionar la Competencia.");
    if (textoPonderacion.trim() === "") faltan.push("Debe ingresar la Ponderación.");
    else if (valor === null) faltan.push("La Ponderación debe ser un número (por ejemplo 7 o 7,5).");
    if (faltan.length > 0 || valor === null) {
      mostrarErrores(faltan, "No se pudo agregar la competencia. Corrija lo siguiente:");
      return;
    }
    const c = competencias.find((x) => String(x.id) === idCompetencia);
    setFilas([...filas, { clave: siguienteClave.current++, idCompetencia: Number(idCompetencia), nombreCompetencia: c?.nombre ?? "", ponderacion: valor }]);
    setIdCompetencia("");
    setTextoPonderacion("");
    // salen los errores de lo que se acaba de agregar; los de los otros campos quedan hasta que se corrijan
    corregir("Debe seleccionar la Competencia.", "Debe ingresar la Ponderación.", "La Ponderación debe ser un número", "competencia a las características");
  };

  // Enter en la ponderacion agrega la competencia (no manda el formulario)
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
    const datos: PuestoAltaDTO = {
      codigo: codigo.trim(),
      nombre: nombre.trim(),
      descripcion: descripcion.trim(),
      idEmpresa: idEmpresa ? Number(idEmpresa) : null,
      competencias: filas.map(({ idCompetencia: id, nombreCompetencia, ponderacion: p }) => ({ idCompetencia: id, nombreCompetencia, ponderacion: p })),
    };
    try {
      await api.post<boolean>("/api/puestos", datos);
      setCreado(datos.nombre);
    } catch (err) {
      if (err instanceof ErrorApi) {
        mostrarErrores(err.todos, err.errores.length > 0 ? err.message : undefined);
        if (err.errores.some((x) => x.startsWith("Ya existe"))) setTimeout(() => campoCodigo.current?.focus(), 0);
      } else {
        mostrarErrores(["No se pudo registrar el puesto"]);
      }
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
    setIdEmpresa("");
    setIdCompetencia("");
    setTextoPonderacion("");
    setFilas([]);
    setSeleccion(null);
    setTimeout(() => campoCodigo.current?.focus(), 0);
  };


  return (
    <>
      <TituloPantalla titulo="Dar de alta puesto" subtitulo="Puestos > Alta" />
      <PanelErrores mensaje={mensaje} errores={errores} />
      <Tarjeta>
        <form onSubmit={aceptar} noValidate>
          <div className="grid gap-x-5 gap-y-3.5 lg:grid-cols-2">
            <CampoTexto ref={campoCodigo} id="codigo" etiqueta="Código" valor={codigo} onCambio={(v) => { setCodigo(v); corregir("el Código", "El Código", "con el código"); }} maxLength={20} mayusculas autoFocus error={hay("el Código", "El Código", "con el código")} />
            <CampoTexto id="nombre" etiqueta="Nombre del puesto" valor={nombre} onCambio={(v) => { setNombre(v); corregir("Nombre del puesto", "con el nombre"); }} maxLength={100} mayusculas error={hay("Nombre del puesto", "con el nombre")} />
            <CampoTexto id="descripcion" etiqueta="Descripción" valor={descripcion} onCambio={(v) => { setDescripcion(v); corregir("la Descripción", "La Descripción"); }} maxLength={500} mayusculas multilinea error={hay("la Descripción", "La Descripción")} className="lg:col-span-2" />
            <Combo
              id="empresa"
              etiqueta="Empresa"
              valor={idEmpresa}
              onCambio={(v) => { setIdEmpresa(v); corregir("la Empresa"); }}
              opciones={empresas.map((x) => ({ valor: String(x.id), texto: x.nombre }))}
              error={hay("la Empresa")}
              className="lg:col-span-2"
            />
          </div>

          <h2 className="mt-5 mb-2.5 text-[14px] font-semibold">Características del puesto</h2>
          <div className="grid gap-x-5 gap-y-3.5 lg:grid-cols-2">
            <Combo
              id="competencia"
              etiqueta="Competencia"
              valor={idCompetencia}
              onCambio={(v) => { setIdCompetencia(v); corregir("la Competencia", "ya fue agregada"); }}
              opciones={competencias.map((x) => ({ valor: String(x.id), texto: x.nombre }))}
              vacio="Seleccione competencia..."
              error={hay("la Competencia", "ya fue agregada", "competencia a las características")}
            />
            <div onKeyDown={enterAgrega}>
              <CampoTexto id="ponderacion" etiqueta="Ponderación (0 a 10)" valor={textoPonderacion} onCambio={(v) => { setTextoPonderacion(v); corregir("onderación"); }} maxLength={5} placeholder="0 – 10" error={hay("onderación")} />
            </div>
          </div>
          <div className="mt-3.5 flex flex-wrap gap-2.5">
            <Boton onClick={agregar}>Agregar competencia</Boton>
            <Boton onClick={quitar} disabled={seleccion === null}>
              Quitar seleccionada
            </Boton>
          </div>
          <div className="mt-3.5">
            <Grilla<Fila>
              columnas={[
                { titulo: "Competencia", valor: (f) => f.nombreCompetencia },
                { titulo: "Ponderación", valor: (f) => ponderacion(f.ponderacion), clase: "w-[160px]" },
              ]}
              filas={filas}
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
        abierto={creado !== null}
        titulo="Confirmación"
        botones={[
          { texto: "SI", onClick: cargarOtro, primario: true },
          { texto: "NO", onClick: () => router.push(VOLVER_A_GESTION) },
        ]}
      >
        {M10(creado ?? "")}
      </Dialogo>
    </>
  );
}
