import { useCallback, useEffect, useState } from 'react'
import { addItem, createOrder, getOrder, getProducts } from './api.js'

const ORDER_KEY = 'miageshop.orderId'
const euros = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' })

export default function App() {
  const [products, setProducts] = useState(null)
  const [order, setOrder] = useState(null)
  const [error, setError] = useState(null)
  const [pendingId, setPendingId] = useState(null)

  const loadProducts = useCallback(
    () => getProducts().then(setProducts).catch((e) => setError(e.message)),
    [],
  )

  useEffect(() => {
    loadProducts()
    // Retrouve la commande en cours après un rechargement de la page
    const id = localStorage.getItem(ORDER_KEY)
    if (id) {
      getOrder(id).then(setOrder).catch((e) => {
        if (e.status === 404) localStorage.removeItem(ORDER_KEY)
      })
    }
  }, [loadProducts])

  async function handleAdd(product) {
    setError(null)
    setPendingId(product.id)
    try {
      const current = order ?? (await createOrder())
      localStorage.setItem(ORDER_KEY, current.id)
      setOrder(current)
      setOrder(await addItem(current.id, product.id, 1))
    } catch (e) {
      if (e.status === 404 && order) {
        // Le service a redémarré et ne connaît plus cette commande
        localStorage.removeItem(ORDER_KEY)
        setOrder(null)
      }
      setError(e.message)
    } finally {
      await loadProducts()
      setPendingId(null)
    }
  }

  return (
    <>
      <header className="top">
        <h1>MiageShop</h1>
        <p>La boutique de la promo</p>
      </header>

      {error && <p className="error" role="alert">{error}</p>}

      <main>
        <section aria-labelledby="products-title">
          <h2 id="products-title">Produits</h2>
          {!products && !error && <p>Chargement…</p>}
          <ul className="products">
            {products?.map((product) => (
              <li key={product.id}>
                <h3>{product.name}</h3>
                <p>{product.description}</p>
                <p className="price">{euros.format(product.price)}</p>
                <p className="stock">
                  {product.stock > 0 ? `${product.stock} en stock` : 'Épuisé'}
                </p>
                <button
                  type="button"
                  disabled={product.stock === 0 || pendingId !== null}
                  onClick={() => handleAdd(product)}
                  aria-label={`Ajouter ${product.name} à la commande`}
                >
                  {pendingId === product.id ? 'Ajout…' : 'Ajouter'}
                </button>
              </li>
            ))}
          </ul>
        </section>

        <OrderSummary order={order} />
      </main>
    </>
  )
}

function OrderSummary({ order }) {
  return (
    <aside aria-labelledby="order-title">
      <h2 id="order-title">Votre commande</h2>
      {!order?.lines.length ? (
        <p>Ajoutez un produit pour commencer.</p>
      ) : (
        <>
          <ul className="lines">
            {order.lines.map((line, index) => (
              <li key={index}>
                <span>{line.quantity} × {line.productName}</span>
                <span>{euros.format(line.unitPrice * line.quantity)}</span>
              </li>
            ))}
          </ul>
          <p className="total">
            <span>Total</span>
            <span>{euros.format(order.total)}</span>
          </p>
        </>
      )}
    </aside>
  )
}
