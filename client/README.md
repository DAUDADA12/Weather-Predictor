# Weather Predictor Client (React)

React + Ant Design + anime.js frontend that displays the latest weather prediction
and live weather data from the Java server.

## Run (dev)
```bash
npm install
npm run dev
```
Dev server proxies `/api/*` to `http://localhost:8080`.

## Build
```bash
npm run build
```
Output in `dist/`.

> Note: do not run `npm audit fix --force`; it upgrades Vite to an incompatible major version.
> If that happens, reset with `npm install vite@^4.5.14`.
