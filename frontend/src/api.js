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
export const setAddress = (orderId, address) =>
  request(`/api/orders/${orderId}/address`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ address }),
  })
export const pay = (orderId) => request(`/api/orders/${orderId}/payment`, { method: 'POST' })
export const getDelivery = (orderId) => request(`/api/deliveries/${orderId}`)
