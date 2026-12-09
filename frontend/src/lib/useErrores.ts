"use client";

import { useState } from "react";

/**
 * Errores del panel de un formulario. Cada campo se marca en rojo si algun mensaje lo nombra (hay)
 * y, cuando el usuario lo corrige, sus mensajes salen del panel (corregir). Si no queda ninguno,
 * tambien sale el titulo, asi el panel no queda mostrando algo que ya se arreglo.
 */
export function useErrores() {
  const [errores, setErrores] = useState<string[]>([]);
  const [mensaje, setMensaje] = useState<string | undefined>();

  const nombra = (e: string, partes: string[]) => partes.some((p) => e.includes(p));
  const hay = (...partes: string[]) => errores.some((e) => nombra(e, partes));

  const corregir = (...partes: string[]) => {
    const quedan = errores.filter((e) => !nombra(e, partes));
    if (quedan.length === errores.length) return;
    setErrores(quedan);
    if (quedan.length === 0) setMensaje(undefined);
  };

  return { errores, setErrores, mensaje, setMensaje, hay, corregir };
}
