export type FieldError = { field: string; message: string };

/** Erro no formato ProblemDetail, que a API e o proxy devolvem. */
export class ApiProblem extends Error {
  constructor(
    public readonly status: number,
    message: string,
    public readonly errors: FieldError[] = [],
  ) {
    super(message);
    this.name = "ApiProblem";
  }
}

const FALLBACK = "Algo deu errado no servidor. Tente de novo em instantes.";

export async function toProblem(response: Response): Promise<ApiProblem> {
  try {
    const body = (await response.json()) as { detail?: string; errors?: FieldError[] };
    return new ApiProblem(response.status, body.detail ?? FALLBACK, body.errors ?? []);
  } catch {
    return new ApiProblem(response.status, FALLBACK);
  }
}

export function errorMessage(error: unknown): string {
  return error instanceof ApiProblem ? error.message : FALLBACK;
}
