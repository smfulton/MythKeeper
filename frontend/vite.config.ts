import { networkInterfaces } from "node:os";
import { defineConfig, type Plugin, type ProxyOptions } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import { renderUnicodeCompact } from "uqr";

const BACKEND = "http://localhost:8080";

/** This computer's addresses on the home network, without those of virtual machines and unplugged adapters. */
function homeAddresses(): string[] {
    return Object.entries(networkInterfaces())
        .filter(([name]) => !/vethernet|wsl|docker|virtual|vmware|loopback|^br-|^veth/i.test(name))
        .flatMap(([, addresses]) => addresses ?? [])
        .filter(({ family, internal, address }) => family === "IPv4" && !internal && /^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(address))
        .map(({ address }) => address);
}

/** Prints the link for phones when the dev server starts (again with u + Enter). It is not in the built app. */
function phoneLink(): Plugin {
    return {
        name: "phone-link",
        apply: "serve",
        configureServer(server) {
            server.printUrls = () => {
                const log = (line: string) => server.config.logger.info(line);
                const local = server.resolvedUrls?.local[0] ?? "";
                const links = homeAddresses().map(address => local.replace("localhost", address));
                log(`  This computer:  ${local}`);
                if (links.length === 0) {
                    log("  Phone:          this computer is not on a home network now");
                    return;
                }
                links.forEach(link => log(`  Phone:          ${link}  (on the same Wi-Fi)`));
                log(`\n${renderUnicodeCompact(links[0], { border: 2 })}\n`);
            };
        }
    };
}

/**
 * For phones: passes calls on to the backend as if they came from this computer. The backend stays as strict as
 * in production, and only this port has to be reachable.
 */
const toBackend: ProxyOptions = {
    target: BACKEND,
    headers: { origin: "http://localhost:5173" },
    configure: proxy => {
        proxy.on("proxyRes", response => {
            // Browsers keep Secure cookies only over HTTPS (or on localhost), so a phone would be signed out soon.
            const cookies = response.headers["set-cookie"];
            if (cookies) {
                response.headers["set-cookie"] = cookies.map(cookie => cookie.replace(/;\s*Secure/gi, ""));
            }
        });
    }
};

export default defineConfig({
    plugins: [
        react(),
        tailwindcss(),
        phoneLink(),
    ],
    // Only for `npm run dev`; a build has none of it.
    server: {
        host: true,
        proxy: {
            "/api": toBackend,
            "/ws": { ...toBackend, ws: true }
        }
    }
});
