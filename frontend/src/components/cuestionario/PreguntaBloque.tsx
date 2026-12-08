import type { ItemOpcionDTO, PreguntaCuestionarioDTO } from "@/lib/tipos";

interface Props {
  numero: number;
  pregunta: PreguntaCuestionarioDTO;
  elegida: number | undefined;
  onElegir: (idOpcion: number) => void;
  faltante: boolean;
}

// cambios de color suaves; si el sistema pide reducir el movimiento, sin animacion
const TRANSICION = "transition-colors duration-150 motion-reduce:transition-none";

/**
 * Una pregunta del bloque con sus opciones (una sola se puede marcar). Con 2 opciones se muestran
 * dos botones grandes; con mas, una escala de casilleros del mismo ancho. Por debajo siguen siendo
 * radios de verdad: flechas para moverse dentro de la pregunta y Tab para pasar a la siguiente.
 */
export default function PreguntaBloque({ numero, pregunta, elegida, onElegir, faltante }: Props) {
  const nombre = `pregunta-${pregunta.idPregunta}`;
  const respondida = elegida !== undefined;
  const borde = faltante ? "border-[1.5px] border-danger bg-danger-fondo" : respondida ? "border-primary-borde bg-tarjeta" : "border-borde bg-tarjeta";
  const circulo = faltante ? "bg-danger" : respondida ? "bg-ok-fuerte" : "bg-primary";
  const opciones = { nombre, opciones: pregunta.opciones, elegida, onElegir, faltante };
  return (
    <fieldset
      role="radiogroup"
      aria-labelledby={`${nombre}-numero ${nombre}-texto`}
      aria-invalid={faltante || undefined}
      data-respondida={respondida || undefined}
      className={`mb-3.5 min-w-0 rounded-[10px] border px-5 py-[18px] shadow-tarjeta ${TRANSICION} ${borde}`}
    >
      <div className="mb-3.5 flex items-start gap-3">
        <span
          id={`${nombre}-numero`}
          className={`mt-px flex h-7 w-7 flex-none items-center justify-center rounded-full text-[13px] font-bold text-white ${TRANSICION} ${circulo}`}
        >
          {numero}
        </span>
        <p id={`${nombre}-texto`} className="min-w-0 flex-1 text-[15px] font-semibold leading-[1.45] tracking-[0.01em]">
          {pregunta.enunciado}
        </p>
        {/* va al costado del texto (no encima), asi no lo pisa aunque sea largo */}
        {respondida && (
          <span className="mt-0.5 flex-none text-[12px] font-semibold text-ok-fuerte" aria-hidden="true">
            ✓ Respondida
          </span>
        )}
      </div>
      {pregunta.opciones.length === 2 ? <DosOpciones {...opciones} /> : <Escala {...opciones} />}
    </fieldset>
  );
}

interface PropsOpciones {
  nombre: string;
  opciones: ItemOpcionDTO[];
  elegida: number | undefined;
  onElegir: (idOpcion: number) => void;
  faltante: boolean;
}

// el radio queda transparente encima de todo el casillero: el click y el teclado caen en el
function Radio({ nombre, opcion, elegida, onElegir }: { nombre: string; opcion: ItemOpcionDTO; elegida: number | undefined; onElegir: (id: number) => void }) {
  return (
    <input
      type="radio"
      name={nombre}
      value={opcion.id ?? ""}
      checked={elegida === opcion.id}
      onChange={() => opcion.id !== null && onElegir(opcion.id)}
      className="peer absolute inset-0 z-10 m-0 h-full w-full cursor-pointer opacity-0"
    />
  );
}

// escala: casilleros del mismo ancho, pegados y con los bordes compartidos (los textos largos bajan de renglon)
function Escala({ nombre, opciones, elegida, onElegir, faltante }: PropsOpciones) {
  return (
    <div
      className={`ml-10 grid overflow-hidden rounded-lg border ${faltante ? "border-danger" : "border-borde-fuerte"}`}
      style={{ gridTemplateColumns: `repeat(${opciones.length}, minmax(0, 1fr))` }}
    >
      {opciones.map((o, i) => {
        const marcada = elegida === o.id;
        return (
          <label key={o.id} className={`group relative flex min-h-[46px] ${i < opciones.length - 1 ? "border-r border-borde-fuerte" : ""}`}>
            <Radio nombre={nombre} opcion={o} elegida={elegida} onElegir={onElegir} />
            <span
              className={`flex w-full items-center justify-center px-1.5 py-2 text-center text-[12.5px] leading-[1.3] ${TRANSICION} ${
                marcada ? "bg-primary font-semibold text-white" : "bg-tarjeta font-medium text-texto-menu group-hover:bg-fondo"
              } peer-focus-visible:shadow-[inset_0_0_0_2px_var(--color-primary),inset_0_0_0_4px_#fff]`}
            >
              {o.descripcion}
            </span>
          </label>
        );
      })}
    </div>
  );
}

// dos opciones (por ejemplo VERDADERO / FALSO): dos botones grandes, el elegido con la tilde
function DosOpciones({ nombre, opciones, elegida, onElegir, faltante }: PropsOpciones) {
  return (
    <div className="ml-10 flex flex-wrap gap-3">
      {opciones.map((o) => {
        const marcada = elegida === o.id;
        return (
          <label key={o.id} className="group relative flex">
            <Radio nombre={nombre} opcion={o} elegida={elegida} onElegir={onElegir} />
            <span
              className={`flex min-h-[46px] min-w-[180px] items-center justify-center gap-2 rounded-lg border-[1.5px] px-4 py-2 text-center text-[14px] font-semibold ${TRANSICION} ${
                marcada
                  ? "border-primary bg-primary text-white"
                  : `${faltante ? "border-danger" : "border-borde-fuerte"} bg-tarjeta text-texto-menu group-hover:bg-fondo`
              } peer-focus-visible:shadow-[0_0_0_3px_var(--color-primary-soft)]`}
            >
              {marcada && <span aria-hidden="true">✓</span>}
              {o.descripcion}
            </span>
          </label>
        );
      })}
    </div>
  );
}
