import "@testing-library/jest-dom/vitest";

// Os gráficos medem o tamanho do contêiner; o jsdom não tem ResizeObserver.
globalThis.ResizeObserver ??= class {
  observe() {}
  unobserve() {}
  disconnect() {}
};
