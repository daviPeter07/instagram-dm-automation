"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { Controller, useForm, useWatch, type FieldErrors } from "react-hook-form";
import { toast } from "sonner";

import { LinkButton } from "@/components/link-button";
import { Notice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { Switch } from "@/components/ui/switch";
import { Textarea } from "@/components/ui/textarea";
import { usePosts } from "@/features/posts/hooks";
import { ApiProblem, errorMessage } from "@/lib/api/problem";

import { useSaveAutomation } from "../hooks";
import { automationSchema, toInput, type AutomationForm as FormValues } from "../schema";
import { LAST_STEP, STEPS, stepOfField } from "../steps";
import { ConversationPreview } from "./conversation-preview";
import { describedBy, Field } from "./field";
import { FormSteps } from "./form-steps";
import { KeywordInput } from "./keyword-input";
import { PostPicker } from "./post-picker";
import { PublicRepliesField } from "./public-replies-field";

type AutomationFormProps = { id?: string; initialValues: FormValues };

export function AutomationForm({ id, initialValues }: AutomationFormProps) {
  const router = useRouter();
  const { data, isError: postsFailed } = usePosts();
  const save = useSaveAutomation(id);
  const {
    control,
    register,
    handleSubmit,
    setError,
    setFocus,
    trigger,
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(automationSchema),
    defaultValues: initialValues,
    shouldFocusError: false,
  });
  const values = useWatch({ control }) as FormValues;

  const [step, setStep] = useState(0);
  // Ao editar, tudo já foi preenchido: qualquer etapa pode ser aberta.
  const [reached, setReached] = useState(id ? LAST_STEP : 0);
  // Cada ida a uma etapa conta, até para a mesma etapa: o foco vai de novo para onde deve.
  const [move, setMove] = useState<{ count: number; field?: keyof FormValues }>({ count: 0 });
  const stepTitle = useRef<HTMLHeadingElement>(null);

  function goTo(target: number, field?: keyof FormValues) {
    setStep(target);
    setReached((current) => Math.max(current, target));
    setMove((current) => ({ count: current.count + 1, field }));
  }

  // O campo só existe depois que a etapa dele aparece na tela. Sem campo, o foco vai para o título,
  // para quem usa teclado ou leitor de tela saber em que etapa está.
  useEffect(() => {
    if (move.count === 0) return;
    if (move.field) setFocus(move.field);
    else stepTitle.current?.focus();
  }, [move, setFocus]);

  async function next() {
    if (await trigger([...STEPS[step].fields], { shouldFocus: true })) goTo(step + 1);
  }

  /** Volta para a primeira etapa com erro e põe o foco no campo dela. */
  function showErrorsOf(fields: string[]) {
    const first = fields.reduce(
      (best, field) => (stepOfField(field) < stepOfField(best) ? field : best),
      fields[0]!,
    );
    // "publicReplies[0]" vem da API; o foco vai para o campo da lista.
    goTo(stepOfField(first), first.replace(/[[.].*$/, "") as keyof FormValues);
  }

  const submit = handleSubmit(
    (form) =>
      save.mutate(toInput(form), {
        onSuccess: (saved) => {
          toast.success(saved.active ? "Automação salva e ativa" : "Automação salva como pausada");
          router.push("/posts");
        },
        onError: (problem) => {
          const fieldErrors = problem instanceof ApiProblem ? problem.errors : [];
          fieldErrors.forEach(({ field, message }) =>
            setError(field as keyof FormValues, { message }),
          );
          if (fieldErrors.length > 0) showErrorsOf(fieldErrors.map(({ field }) => field));
          toast.error(fieldErrors[0]?.message ?? errorMessage(problem));
        },
      }),
    (invalid: FieldErrors<FormValues>) => showErrorsOf(Object.keys(invalid)),
  );

  // "Continuar" e Enter num campo enviam o formulário: antes da revisão, só avançam.
  function onSubmit(event: FormEvent<HTMLFormElement>) {
    if (step < LAST_STEP) {
      event.preventDefault();
      void next();
    } else {
      void submit(event);
    }
  }

  const replies = values.publicReplies.map((reply) => reply.trim()).filter(Boolean);
  const keywords = values.keywords.map((word) => word.toLocaleUpperCase("pt-BR"));
  const chosenPosts =
    values.target === "ALL_MEDIA" ? "Todos os posts" : plural(values.mediaIds.length);

  return (
    <form onSubmit={onSubmit} noValidate className="space-y-8">
      <FormSteps current={step} reached={reached} onSelect={(target) => goTo(target)} />

      <div className="grid items-start gap-8 lg:grid-cols-[1fr_22rem]">
        <div className="space-y-6">
          <header>
            <h2
              ref={stepTitle}
              tabIndex={-1}
              className="text-lg font-bold tracking-tight outline-none"
            >
              {STEPS[step].title}
            </h2>
            <p className="text-sm text-muted-foreground">{STEPS[step].description}</p>
          </header>

          {step === 0 && (
            <div className="space-y-4">
              <Controller
                control={control}
                name="target"
                render={({ field }) => (
                  <div
                    role="radiogroup"
                    aria-label="Onde vale"
                    className="flex flex-wrap gap-5 text-sm"
                  >
                    <Choice
                      name="target"
                      label="Posts escolhidos"
                      checked={field.value === "SPECIFIC_MEDIA"}
                      onSelect={() => field.onChange("SPECIFIC_MEDIA")}
                    />
                    <Choice
                      name="target"
                      label="Todos os posts"
                      checked={field.value === "ALL_MEDIA"}
                      onSelect={() => field.onChange("ALL_MEDIA")}
                    />
                  </div>
                )}
              />
              {values.target === "SPECIFIC_MEDIA" ? (
                <Controller
                  control={control}
                  name="mediaIds"
                  render={({ field }) =>
                    data ? (
                      <PostPicker
                        posts={data.posts}
                        value={field.value}
                        onChange={field.onChange}
                      />
                    ) : postsFailed ? (
                      <p role="alert" className="text-sm text-destructive">
                        Não foi possível carregar os posts. Recarregue a página para escolher
                        outros.
                      </p>
                    ) : (
                      <Skeleton className="h-28" role="status" aria-label="Carregando posts" />
                    )
                  }
                />
              ) : (
                <p className="text-sm text-muted-foreground">
                  Um post que tenha a própria palavra continua usando a dele.
                </p>
              )}
              {errors.mediaIds?.message && (
                <p role="alert" className="text-sm text-destructive">
                  {errors.mediaIds.message}
                </p>
              )}
            </div>
          )}

          {step === 1 && (
            <div className="space-y-5">
              <Field
                id="keywords"
                label="Palavras que disparam a resposta"
                hint="Aperte Enter para incluir variações. Acentos e maiúsculas não fazem diferença."
                error={errors.keywords?.message}
              >
                <Controller
                  control={control}
                  name="keywords"
                  render={({ field }) => (
                    <KeywordInput
                      {...describedBy("keywords", errors.keywords?.message)}
                      ref={field.ref}
                      value={field.value}
                      onChange={field.onChange}
                    />
                  )}
                />
              </Field>
              <Controller
                control={control}
                name="matchType"
                render={({ field }) => (
                  <div role="radiogroup" aria-label="Como comparar" className="space-y-2 text-sm">
                    <Choice
                      name="matchType"
                      label="A palavra aparece em qualquer lugar do comentário"
                      checked={field.value === "CONTAINS"}
                      onSelect={() => field.onChange("CONTAINS")}
                    />
                    <Choice
                      name="matchType"
                      label="O comentário é só a palavra"
                      checked={field.value === "EXACT"}
                      onSelect={() => field.onChange("EXACT")}
                    />
                  </div>
                )}
              />
            </div>
          )}

          {step === 2 && (
            <div className="space-y-5">
              <Field
                id="dmText"
                label="Texto"
                hint="{username} vira o nome de quem comentou. Avise que a mensagem é automática."
                error={errors.dmText?.message}
              >
                <Textarea
                  {...register("dmText")}
                  {...describedBy("dmText", errors.dmText?.message)}
                  rows={6}
                />
              </Field>
              <Field
                id="productUrl"
                label="Link do produto"
                hint="Opcional. Entra abaixo do texto."
                error={errors.productUrl?.message}
              >
                <Input
                  {...register("productUrl")}
                  {...describedBy("productUrl", errors.productUrl?.message)}
                  type="url"
                  inputMode="url"
                  placeholder="https://"
                />
              </Field>
              <div className="grid gap-4 sm:grid-cols-2">
                <Field
                  id="whatsappNumber"
                  label="WhatsApp"
                  hint="Opcional. Com código do país e DDD."
                  error={errors.whatsappNumber?.message}
                >
                  <Input
                    {...register("whatsappNumber")}
                    {...describedBy("whatsappNumber", errors.whatsappNumber?.message)}
                    inputMode="tel"
                    placeholder="55 92 99999-9999"
                  />
                </Field>
                <Field
                  id="whatsappMessage"
                  label="Mensagem já escrita no WhatsApp"
                  error={errors.whatsappMessage?.message}
                >
                  <Input
                    {...register("whatsappMessage")}
                    {...describedBy("whatsappMessage", errors.whatsappMessage?.message)}
                    placeholder="Olá! Vim pelo Instagram."
                  />
                </Field>
              </div>
              <details
                className="rounded-lg border px-4 py-3 text-sm"
                open={
                  Boolean(errors.utmSource || errors.utmMedium || errors.utmCampaign) || undefined
                }
              >
                <summary className="cursor-pointer font-semibold">
                  Rastrear de onde veio o clique (UTM)
                </summary>
                <div className="mt-3 grid gap-4 sm:grid-cols-3">
                  <Field id="utmSource" label="Origem" error={errors.utmSource?.message}>
                    <Input id="utmSource" {...register("utmSource")} />
                  </Field>
                  <Field id="utmMedium" label="Meio" error={errors.utmMedium?.message}>
                    <Input id="utmMedium" {...register("utmMedium")} />
                  </Field>
                  <Field id="utmCampaign" label="Campanha" error={errors.utmCampaign?.message}>
                    <Input id="utmCampaign" {...register("utmCampaign")} placeholder="operis" />
                  </Field>
                </div>
              </details>
              <PublicRepliesField control={control} errors={errors.publicReplies} />
            </div>
          )}

          {step === 3 && (
            <div className="space-y-6">
              <dl className="divide-y rounded-lg border bg-card text-sm">
                <Summary label="Post" onChange={() => goTo(0)} changeLabel="Alterar post">
                  {chosenPosts}
                </Summary>
                <Summary label="Palavra" onChange={() => goTo(1)} changeLabel="Alterar palavra">
                  {keywords.join(", ")}
                  <span className="text-muted-foreground">
                    {values.matchType === "EXACT" ? " (só a palavra)" : " (em qualquer lugar)"}
                  </span>
                </Summary>
                <Summary label="Mensagem" onChange={() => goTo(2)} changeLabel="Alterar mensagem">
                  <span className="line-clamp-2 whitespace-pre-line">{values.dmText}</span>
                </Summary>
                <Summary
                  label="No comentário"
                  onChange={() => goTo(2, replies.length > 0 ? "publicReplies" : undefined)}
                  changeLabel="Alterar resposta no comentário"
                >
                  {replies.length === 0 ? (
                    <span className="text-muted-foreground">Não responde no comentário</span>
                  ) : (
                    <ul className="space-y-1">
                      {replies.map((reply) => (
                        <li key={reply}>{reply}</li>
                      ))}
                    </ul>
                  )}
                </Summary>
              </dl>
              <Field
                id="name"
                label="Nome da automação"
                hint="Só aparece aqui no painel."
                error={errors.name?.message}
              >
                <Input {...register("name")} {...describedBy("name", errors.name?.message)} />
              </Field>
              <Controller
                control={control}
                name="active"
                render={({ field }) => (
                  <label className="flex items-center gap-3 text-sm">
                    <Switch checked={field.value} onCheckedChange={field.onChange} />
                    {field.value
                      ? "Ativa: responde aos comentários"
                      : "Pausada: não responde ninguém"}
                  </label>
                )}
              />
              {data && !data.account && (
                <Notice title="Conecte a conta do Instagram antes de salvar" />
              )}
            </div>
          )}

          <div className="flex flex-wrap gap-2 border-t pt-6">
            {step > 0 && (
              <Button type="button" variant="outline" size="lg" onClick={() => goTo(step - 1)}>
                Voltar
              </Button>
            )}
            {step < LAST_STEP ? (
              <Button type="submit" size="lg">
                Continuar
              </Button>
            ) : (
              <>
                <Button
                  type="submit"
                  size="lg"
                  disabled={save.isPending}
                  // O segundo clique de um clique duplo em "Continuar" cai aqui: não salva sem revisão.
                  onClick={(event) => event.detail > 1 && event.preventDefault()}
                >
                  {save.isPending ? "Salvando" : "Salvar automação"}
                </Button>
                <LinkButton href="/posts" variant="outline">
                  Cancelar
                </LinkButton>
              </>
            )}
          </div>
        </div>

        {step > 0 && (
          <div
            className={
              step < LAST_STEP ? "hidden lg:sticky lg:top-6 lg:block" : "lg:sticky lg:top-6"
            }
          >
            <ConversationPreview
              account={data?.account?.username}
              keyword={values.keywords[0]}
              publicReply={replies[0]}
              message={{
                dmText: values.dmText,
                productUrl: values.productUrl,
                utmSource: values.utmSource,
                utmMedium: values.utmMedium,
                utmCampaign: values.utmCampaign,
                whatsappNumber: values.whatsappNumber.replace(/\D/g, ""),
                whatsappMessage: values.whatsappMessage,
              }}
            />
          </div>
        )}
      </div>
    </form>
  );
}

const plural = (count: number) => (count === 1 ? "1 post" : `${count} posts`);

type SummaryProps = {
  label: string;
  changeLabel: string;
  onChange: () => void;
  children: React.ReactNode;
};

function Summary({ label, changeLabel, onChange, children }: SummaryProps) {
  return (
    <div className="flex items-start gap-4 px-4 py-3">
      <dt className="w-20 shrink-0 font-semibold">{label}</dt>
      <dd className="min-w-0 flex-1">{children}</dd>
      <Button type="button" variant="ghost" size="sm" onClick={onChange} aria-label={changeLabel}>
        Alterar
      </Button>
    </div>
  );
}

type ChoiceProps = { name: string; label: string; checked: boolean; onSelect: () => void };

function Choice({ name, label, checked, onSelect }: ChoiceProps) {
  return (
    <label className="flex items-center gap-2">
      <input
        type="radio"
        name={name}
        checked={checked}
        onChange={onSelect}
        className="size-4 accent-primary"
      />
      {label}
    </label>
  );
}
