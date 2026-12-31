// Adresses relatives : la gateway envoie /api/... au bon service
async function request(path, options) {
  let response
  try {
    response = await fetch(path, options)
  } catch {
    throw new Error('Boutique injoignable. Vérifiez votre connexion.')
  }
  if (!response.ok) {
    const problem = await response.json().catch(() => null)
    const error = new Error(problem?.detail ?? 'Service indisponible, réessayez dans un instant.')
    error.status = response.status
    throw error
  }
  return response.json()
}

export const getProducts = () => request('/api/products')
export const getOrder = (id) => request(`/api/orders/${id}`)
export const createOrder = () => request('/api/orders', { method: 'POST' })
export const addItem = (orderId, productId, quantity) =>
  request(`/api/orders/${orderId}/items`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ productId, quantity }),
  })
