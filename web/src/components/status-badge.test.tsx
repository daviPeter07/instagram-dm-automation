import { render, screen } from "@testing-library/react";

import { StatusBadge } from "./status-badge";

describe("StatusBadge", () => {
  it("mostra 'Online' quando a API está UP", () => {
    render(<StatusBadge status="UP" />);
    expect(screen.getByText("Online")).toBeInTheDocument();
  });

  it("mostra 'Fora do ar' quando a API está DOWN", () => {
    render(<StatusBadge status="DOWN" />);
    expect(screen.getByText("Fora do ar")).toBeInTheDocument();
  });
});
