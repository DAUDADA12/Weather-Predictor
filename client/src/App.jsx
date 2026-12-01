import { useEffect, useState } from 'react'
import {
  Card, Statistic, Tag, Spin, Typography, Row, Col, Alert, Button, Progress, Space,
} from 'antd'
import { ReloadOutlined, CloudOutlined, DashboardOutlined } from '@ant-design/icons'
import { animate, stagger } from 'animejs'
import Background, { getWeatherMode } from './Background'
import './App.css'
import './Background.css'

const { Title, Text, Paragraph } = Typography

const WMO_ICON = {
  0: '☀️', 1: '🌤️', 2: '⛅', 3: '☁️',
  45: '🌫️', 48: '🌫️',
  51: '🌦️', 53: '🌦️', 55: '🌧️',
  61: '🌧️', 63: '🌧️', 65: '🌧️',
  71: '🌨️', 73: '🌨️', 75: '🌨️',
  80: '🌦️', 81: '🌧️', 82: '⛈️',
  95: '⛈️', 96: '⛈️', 99: '⛈️',
}

function App() {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [refreshing, setRefreshing] = useState(false)
  const [mode, setMode] = useState('cloudy')

  const fetchData = async () => {
    setRefreshing(true)
    setError(null)
    try {
      const res = await fetch('/api/getweather')
      if (!res.ok) throw new Error('Failed to fetch weather data')
      const json = await res.json()
      setData(json)
      const p = json?.prediction?.prediction || json?.prediction || {}
      const w = json?.weatherData || {}
      setMode(getWeatherMode(p, w))
    } catch (e) {
      setError(e.message)
    } finally {
      setLoading(false)
      setRefreshing(false)
    }
  }

  useEffect(() => {
    fetchData()
    const id = setInterval(fetchData, 60000)
    return () => clearInterval(id)
  }, [])

  useEffect(() => {
    if (data) {
      animate('.weather-card', {
        translateY: [50, 0],
        opacity: [0, 1],
        delay: stagger(150),
        duration: 900,
        ease: 'outExpo',
      })
      animate('.stat-value', {
        scale: [0.6, 1],
        opacity: [0, 1],
        delay: stagger(80, { start: 300 }),
        duration: 700,
        ease: 'outBack',
      })
    }
  }, [data])

  const pred = data?.prediction?.prediction || data?.prediction || {}
  const weather = data?.weatherData || {}
  const cur = weather.current || {}
  const daily = weather.daily || {}
  const wmo = Number(cur.weather_code)
  const icon = WMO_ICON[wmo] || '🌤️'

  return (
    <div className="app-container">
      <Background mode={mode} />
      <header className="app-header">
        <div className="header-inner">
          <div className="brand">
            <CloudOutlined className="brand-icon" />
            <div>
              <Title level={3} className="brand-title">WeatherMoris</Title>
              <Text className="brand-sub">KNN prediction · Open-Meteo live data</Text>
            </div>
          </div>
          <Button
            type="primary"
            icon={<ReloadOutlined spin={refreshing} />}
            onClick={fetchData}
            loading={refreshing}
            className="refresh-btn"
          >
            Refresh
          </Button>
        </div>
      </header>

      <main className="app-main">
        {loading && !data && (
          <div className="center"><Spin size="large" /></div>
        )}

        {error && (
          <Alert
            type="error"
            message="Could not load data"
            description={error}
            showIcon
            style={{ maxWidth: 720, margin: '0 auto 24px' }}
          />
        )}

        {data && (
          <Row gutter={[24, 24]} justify="center">
            {/* Prediction card */}
            <Col xs={24} sm={24} md={12} lg={12} xl={12}>
              <Card className="weather-card glass" bordered={false}>
                <div className="card-head">
                  <DashboardOutlined className="card-icon" />
                  <Title level={4} className="card-title">Prediction</Title>
                </div>

                <div className="big-condition">
                  <span className="condition-text">{pred.condition || '—'}</span>
                </div>

                <Space size="middle" wrap style={{ marginTop: 12 }}>
                  <Tag
                    color={pred.probability === 'High' ? 'red' : pred.probability === 'Medium' ? 'orange' : 'green'}
                    className="prob-tag"
                  >
                    {pred.probability || '—'} probability
                  </Tag>
                  <Text type="secondary">k = {data?.prediction?.k ?? '—'}</Text>
                </Space>

                <div style={{ marginTop: 20 }}>
                  <Text className="stat-label">Confidence</Text>
                  <Progress
                    percent={pred.confidence != null ? Math.round(pred.confidence * 100) : 0}
                    strokeColor={{ '0%': '#1890ff', '100%': '#52c41a' }}
                    trailColor="rgba(0,0,0,0.08)"
                  />
                </div>

                <Paragraph type="secondary" style={{ marginTop: 16, marginBottom: 0 }}>
                  Based on the {data?.prediction?.k ?? ''} nearest neighbours in the Mauritius
                  meteo dataset (min/max temp, wind speed/gust/direction, day &amp; month).
                </Paragraph>
              </Card>
            </Col>

            {/* Live weather card */}
            <Col xs={24} sm={24} md={12} lg={12} xl={12}>
              <Card className="weather-card glass" bordered={false}>
                <div className="card-head">
                  <span className="wmo-icon">{icon}</span>
                  <Title level={4} className="card-title">Live Weather</Title>
                </div>

                <div className="weather-main">
                  <span className="temp-big">{cur.temperature_2m ?? '—'}</span>
                  <span className="temp-unit">°C</span>
                  <Text className="wmo-desc">{cur.wmo_description}</Text>
                </div>

                <Row gutter={[12, 12]} style={{ marginTop: 16 }}>
                  {[
                    { title: 'Humidity', value: cur.relative_humidity_2m, suffix: '%' },
                    { title: 'Wind', value: cur.wind_speed_10m, suffix: ' km/h' },
                    { title: 'Gust', value: cur.wind_gusts_10m, suffix: ' km/h' },
                    { title: 'Pressure', value: cur.pressure_msl, suffix: ' hPa' },
                    { title: 'Precip', value: cur.precipitation, suffix: ' mm' },
                    { title: 'Min/Max', value: `${daily.temperature_2m_min ?? '—'}/${daily.temperature_2m_max ?? '—'}`, suffix: '°' },
                  ].map((s) => (
                    <Col xs={12} sm={8} key={s.title}>
                      <div className="stat-box">
                        <Text className="stat-label">{s.title}</Text>
                        <div className="stat-value">
                          {s.value}{s.suffix}
                        </div>
                      </div>
                    </Col>
                  ))}
                </Row>

                <Text type="secondary" style={{ display: 'block', marginTop: 12 }}>
                  {weather.location && `Lat ${weather.location.latitude}, Lon ${weather.location.longitude}`}
                </Text>
              </Card>
            </Col>
          </Row>
        )}
      </main>

      <footer className="app-footer">
        <Text type="secondary">Refreshes every 60s · Data: Open-Meteo · Model: KNN (Java)</Text>
      </footer>
    </div>
  )
}

export default App
