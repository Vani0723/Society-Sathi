import { useEffect, useRef, useState } from 'react'
import jsQR from 'jsqr'

/**
 * Camera QR scanner. Calls onScan(text) once for the first QR found, then stops.
 * Needs a secure context (https or localhost) for camera access.
 */
export default function QrScanner({ onScan, onClose }) {
  const videoRef = useRef(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    let stream
    let timer
    let done = false
    const canvas = document.createElement('canvas')
    const ctx = canvas.getContext('2d', { willReadFrequently: true })

    const tick = () => {
      const video = videoRef.current
      if (done || !video) return
      if (video.readyState === video.HAVE_ENOUGH_DATA) {
        // Scan a downscaled frame: fast enough on cheap phones.
        const scale = Math.min(1, 640 / video.videoWidth)
        canvas.width = Math.round(video.videoWidth * scale)
        canvas.height = Math.round(video.videoHeight * scale)
        ctx.drawImage(video, 0, 0, canvas.width, canvas.height)
        const img = ctx.getImageData(0, 0, canvas.width, canvas.height)
        const code = jsQR(img.data, img.width, img.height, { inversionAttempts: 'dontInvert' })
        if (code?.data) {
          done = true
          navigator.vibrate?.(120)
          onScan(code.data)
          return
        }
      }
      timer = setTimeout(tick, 150)
    }

    if (!navigator.mediaDevices?.getUserMedia) {
      setError('Camera not available here. The page must be opened over https (or on localhost). Type the 6-digit code instead.')
      return
    }
    navigator.mediaDevices
      .getUserMedia({ video: { facingMode: 'environment' }, audio: false })
      .then((s) => {
        stream = s
        if (done || !videoRef.current) return s.getTracks().forEach((t) => t.stop())
        videoRef.current.srcObject = s
        videoRef.current.play().catch(() => {})
        tick()
      })
      .catch((e) => setError(e.name === 'NotAllowedError'
        ? 'Camera permission was denied. Allow camera access in the browser settings, or type the 6-digit code.'
        : `Could not open camera (${e.message}). Type the 6-digit code instead.`))

    return () => {
      done = true
      clearTimeout(timer)
      stream?.getTracks().forEach((t) => t.stop())
    }
  }, [onScan])

  return (
    <div className="scanner">
      {error ? <div className="error">{error}</div> : (
        <div className="scanner-view">
          <video ref={videoRef} playsInline muted />
          <div className="scanner-frame" />
        </div>
      )}
      <div className="row between">
        <span className="small muted">{error ? '' : 'Point the camera at the gate pass QR'}</span>
        <button className="secondary small" onClick={onClose}>Close camera</button>
      </div>
    </div>
  )
}
