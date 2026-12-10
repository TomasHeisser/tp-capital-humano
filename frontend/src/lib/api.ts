// Cliente de la API REST. Agrega el token, convierte los errores en ErrorApi
// y si el token vencio manda de vuelta al login.
import { borrarSesion, leerSesion } from "./sesion";
import type { ArchivoDTO, ErrorDTO } from "./tipos";

const URL_API = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

export class ErrorApi extends Error {
  constructor(
    public readonly status: number,
    mensaje: string,
    public readonly errores: string[] = [],
  ) {
    super(mensaje);
  }

  // mensaje + errores en una lista, para el panel de errores
  get todos(): string[] {
    return this.errores.length > 0 ? this.errores : [this.message];
  }
}

type Parametros = Record<string, string | number | null | undefined>;

function armarUrl(ruta: string, parametros?: Parametros): string {
  const url = new URL(URL_API + ruta);
  Object.entries(parametros ?? {}).forEach(([k, v]) => {
    if (v !== null && v !== undefined && String(v).trim() !== "") url.searchParams.set(k, String(v).trim());
  });
  return url.toString();
}

async function pedir(metodo: string, ruta: string, cuerpo?: unknown, parametros?: Parametros, senial?: AbortSignal): Promise<Response> {
  const sesion = leerSesion();
  const encabezados: Record<string, string> = {};
  if (sesion) encabezados["Authorization"] = `Bearer ${sesion.token}`;
  if (cuerpo !== undefined && !(cuerpo instanceof FormData)) encabezados["Content-Type"] = "application/json";

  let respuesta: Response;
  try {
    respuesta = await fetch(armarUrl(ruta, parametros), {
      method: metodo,
      headers: encabezados,
      body: cuerpo === undefined ? undefined : cuerpo instanceof FormData ? cuerpo : JSON.stringify(cuerpo),
      signal: senial,
    });
  } catch {
    if (senial?.aborted) throw new ErrorApi(0, "Se canceló el envío.");
    throw new ErrorApi(0, "No se pudo conectar con el servidor. Verifique que el sistema esté en funcionamiento.");
  }

  if (respuesta.status === 401 && ruta !== "/api/auth/login") {
    // sesion vencida o invalida: recarga entera a proposito, asi no queda nada de la sesion en memoria
    borrarSesion();
    // eslint-disable-next-line @next/next/no-location-assign-relative-destination
    window.location.href = "/login";
    throw new ErrorApi(401, "La sesión venció. Vuelva a ingresar.");
  }
  if (!respuesta.ok) {
    let error: ErrorDTO = { mensaje: "Ocurrió un error inesperado. Intente nuevamente", errores: [] };
    try {
      error = (await respuesta.json()) as ErrorDTO;
    } catch {
      // vino sin cuerpo: queda el mensaje generico
    }
    throw new ErrorApi(respuesta.status, error.mensaje, error.errores ?? []);
  }
  return respuesta;
}

async function json<T>(r: Response): Promise<T> {
  const texto = await r.text();
  return (texto ? JSON.parse(texto) : null) as T;
}

export const api = {
  get: async <T>(ruta: string, parametros?: Parametros) => json<T>(await pedir("GET", ruta, undefined, parametros)),
  post: async <T>(ruta: string, cuerpo?: unknown) => json<T>(await pedir("POST", ruta, cuerpo ?? {})),
  put: async <T>(ruta: string, cuerpo: unknown) => json<T>(await pedir("PUT", ruta, cuerpo)),
  del: async <T>(ruta: string) => json<T>(await pedir("DELETE", ruta)),

  /** Sube un archivo (multipart) en el campo indicado. Con la senial se puede cortar la subida (AbortController). */
  subir: async <T>(ruta: string, campo: string, archivo: File, senial?: AbortSignal) => {
    const datos = new FormData();
    datos.append(campo, archivo);
    return json<T>(await pedir("POST", ruta, datos, undefined, senial));
  },

  /**
   * Pide un ArchivoDTO (nombre y contenido en base64), arma el archivo y abre el dialogo
   * del navegador para guardarlo. Devuelve el nombre del archivo.
   */
  descargar: async (ruta: string) => {
    const archivo = await json<ArchivoDTO>(await pedir("GET", ruta));
    const bytes = Uint8Array.from(atob(archivo.contenido), (c) => c.charCodeAt(0));
    const enlace = document.createElement("a");
    enlace.href = URL.createObjectURL(new Blob([bytes]));
    enlace.download = archivo.nombre;
    enlace.click();
    // se libera un rato despues: si se revoca enseguida, algunos navegadores (Safari) cortan la descarga
    const url = enlace.href;
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    return archivo.nombre;
  },
};
