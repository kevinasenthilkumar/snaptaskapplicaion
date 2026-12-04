import { useEffect, useState } from 'react'
import { checkBackendHealth, type BackendHealthStatus } from '@/services/healthService'

export function useApiHealth() {
  const [status, setStatus] = useState<BackendHealthStatus>({
    reachable: false,
    message: 'Checking PHP backend...',
  })
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let active = true

    checkBackendHealth()
      .then((result) => {
        if (active) setStatus(result)
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [])

  return { status, loading }
}
