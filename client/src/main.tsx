import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { registerSW } from "virtual:pwa-register";
import { provideGlobalGridOptions, themeQuartz } from "ag-grid-community";
import "./index.css";
import App from "./app/App.tsx";

// Configure AG Grid modern Theming API globally with default Quartz theme
provideGlobalGridOptions({
  theme: themeQuartz,
});

registerSW({
  immediate: true,
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
