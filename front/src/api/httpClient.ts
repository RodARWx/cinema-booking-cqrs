const unexpectedErrorMessage = 'No se pudo completar la operación. Inténtalo de nuevo.'

const messagesByRule: Record<string, string> = {
  SeatAlreadyTaken: 'Alguna de las butacas elegidas acaba de venderse. Elige otras.',
  SeatNotInAuditorium: 'Alguna de las butacas elegidas no existe en esta sala.',
  InvalidSeatQuantity: 'Puedes comprar entre 1 y 10 butacas.',
  ScreeningAlreadyStarted: 'La función ya empezó, no se pueden comprar entradas.',
  CancellationDeadlineExceeded: 'Solo puedes cancelar hasta 2 horas antes de la función.',
  ScreeningNotStartedYet: 'Solo puedes calificar después de que la función haya empezado.',
  TicketPurchaseNotConfirmedForScreening: 'Solo puedes calificar si tienes una compra confirmada para esta función.',
  InvalidRatingStars: 'La calificación debe estar entre 1 y 5 estrellas.',
}

async function readErrorMessage(response: Response): Promise<string> {
  try {
    const problemDetail: { rule?: string } = await response.json()
    return messagesByRule[problemDetail.rule ?? ''] ?? unexpectedErrorMessage
  } catch {
    return unexpectedErrorMessage
  }
}

async function sendRequest(path: string, options?: RequestInit): Promise<Response> {
  let response: Response
  try {
    response = await fetch(path, options)
  } catch {
    throw new Error('No hay conexión con el servidor.')
  }
  if (!response.ok) {
    throw new Error(await readErrorMessage(response))
  }
  return response
}

export async function getJson<View>(path: string): Promise<View> {
  const response = await sendRequest(path)
  return response.json()
}

export async function postJson<ResponseBody>(path: string, requestBody: unknown): Promise<ResponseBody> {
  const response = await sendRequest(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(requestBody),
  })
  return response.json()
}

export async function deleteResource(path: string): Promise<void> {
  await sendRequest(path, { method: 'DELETE' })
}
