// Runs before the page is drawn, so that dark mode doesn't start with a flash of light.
// ThemeProvider takes over from here; both read the same setting.
try {
    var saved = localStorage.getItem("theme");
    var dark = saved ? saved === "dark" : matchMedia("(prefers-color-scheme: dark)").matches;
    document.documentElement.classList.toggle("dark", dark);
} catch {
    // No storage: ThemeProvider decides.
}
