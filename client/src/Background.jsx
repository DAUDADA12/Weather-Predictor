import { useMemo } from 'react'
import './Background.css'

function Background({ mode }) {
  const rainDrops = useMemo(() => Array.from({ length: 70 }, (_, i) => ({
    id: i,
    left: Math.random() * 100,
    delay: Math.random() * 2,
    duration: 0.6 + Math.random() * 0.6,
    opacity: 0.3 + Math.random() * 0.5,
  })), [mode])

  const stars = useMemo(() => Array.from({ length: 50 }, (_, i) => ({
    id: i,
    left: Math.random() * 100,
    top: Math.random() * 60,
    size: 1 + Math.random() * 2,
    delay: Math.random() * 3,
  })), [mode])

  const clouds = useMemo(() => Array.from({ length: 4 }, (_, i) => ({
    id: i,
    top: 5 + i * 12,
    delay: i * 4,
    duration: 25 + i * 5,
  })), [mode])

  return (
    <div className={`bg bg-${mode}`}>
      {mode === 'sunny' && (
        <>
          <div className="sun" />
          <div className="sun-rays" />
        </>
      )}

      {mode === 'night' && (
        <>
          <div className="moon" />
          {stars.map((s) => (
            <span
              key={s.id}
              className="star"
              style={{
                left: `${s.left}%`,
                top: `${s.top}%`,
                width: s.size,
                height: s.size,
                animationDelay: `${s.delay}s`,
              }}
            />
          ))}
        </>
      )}

      {(mode === 'rain' || mode === 'storm') && (
        <>
          {rainDrops.map((d) => (
            <span
              key={d.id}
              className="raindrop"
              style={{
                left: `${d.left}%`,
                animationDelay: `${d.delay}s`,
                animationDuration: `${d.duration}s`,
                opacity: d.opacity,
              }}
            />
          ))}
          {mode === 'storm' && <div className="lightning" />}
        </>
      )}

      {(mode === 'cloudy' || mode === 'rain' || mode === 'storm') && (
        clouds.map((c) => (
          <div
            key={c.id}
            className="cloud"
            style={{
              top: `${c.top}%`,
              animationDelay: `${c.delay}s`,
              animationDuration: `${c.duration}s`,
            }}
          />
        ))
      )}
    </div>
  )
}

export function getWeatherMode(prediction, weatherData) {
  const cond = (prediction?.condition || '').toLowerCase()
  const wmo = Number(weatherData?.current?.weather_code)
  // Mauritius is UTC+4
  const hour = (new Date().getUTCHours() + 4) % 24
  const isNight = hour >= 19 || hour < 6

  const isRain = cond.includes('rain') || cond.includes('shower') || cond.includes('ts') ||
    (wmo >= 51 && wmo <= 67) || (wmo >= 80 && wmo <= 99)
  const isStorm = cond.includes('thunder') || cond.includes('ts') || wmo >= 95
  const isClear = wmo === 0 || wmo === 1 || cond.includes('fair') || cond.includes('clear') || cond.includes('sunny')

  if (isRain) return isStorm ? 'storm' : 'rain'
  if (isNight) return 'night'
  if (isClear) return 'sunny'
  return 'cloudy'
}
export default Background
