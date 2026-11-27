import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { registerSW } from "virtual:pwa-register";
import { provideGlobalGridOptions, themeQuartz } from "ag-grid-community";
import { initAgGridTopScroll } from "./lib/agGridTopScroll.ts";
import "./index.css";
import App from "./app/App.tsx";

// Configure AG Grid modern Theming API globally with default Quartz theme
provideGlobalGridOptions({
  theme: themeQuartz,
});

// Initialize top horizontal scrollbar for all AG Grid tables
initAgGridTopScroll();

registerSW({
  immediate: true,
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
