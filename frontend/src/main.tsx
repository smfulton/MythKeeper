import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import App from "./App.tsx";
import ErrorBoundary from "./errors/ErrorBoundary";
import { watchForErrors } from "./errors/errorReporting";
import "./index.css";

watchForErrors();

// AuthProvider lives inside App (within the router), so it is not repeated here.
createRoot(document.getElementById("root")!).render(
    <StrictMode>
        <ErrorBoundary>
            <App />
        </ErrorBoundary>
    </StrictMode>
);
