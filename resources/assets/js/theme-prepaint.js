(() => {
  const root = document.documentElement;
  let theme = "light";

  try {
    const storedTheme = window.localStorage.getItem("theme");
    if (storedTheme === "light" || storedTheme === "dark" || storedTheme === "deep-dark") {
      theme = storedTheme;
    }
  } catch (_error) {
    // Storage can be unavailable in hardened/private contexts. Light is the renderer default.
  }

  const colorScheme = theme === "light" ? "light" : "dark";
  root.setAttribute("data-mui-color-scheme", colorScheme);
  root.setAttribute("data-fkr-theme", theme);
})();
