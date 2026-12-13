"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useRouter } from "next/navigation";
import { Controller, useForm, useWatch } from "react-hook-form";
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
import { ConversationPreview } from "./conversation-preview";
import { describedBy, Field } from "./field";
import { KeywordInput } from "./keyword-input";
import { PostPicker } from "./post-picker";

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
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(automationSchema),
    defaultValues: initialValues,
  });
  const values = useWatch({ control }) as FormValues;

  const submit = handleSubmit((form) =>
    save.mutate(toInput(form), {
      onSuccess: (saved) => {
        toast.success(saved.active ? "Automação salva e ativa" : "Automação salva como pausada");
        router.push("/posts");
      },
      onError: (problem) => {
        const fieldErrors = problem instanceof ApiProblem ? problem.errors : [];
        fieldErrors.forEach(({ field, message }, index) =>
          setError(field as keyof FormValues, { message }, { shouldFocus: index === 0 }),
        );
        toast.error(fieldErrors[0]?.message ?? errorMessage(problem));
      },
    }),
  );

  const replyError =
    errors.publicReplies?.message ??
    errors.publicReplies?.root?.message ??
    errors.publicReplies?.find?.((error) => error?.message)?.message;

  return (
    <form onSubmit={submit} noValidate className="grid items-start gap-8 lg:grid-cols-[1fr_22rem]">
      <div className="space-y-10">
        <Section title="Onde vale">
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
                  <PostPicker posts={data.posts} value={field.value} onChange={field.onChange} />
                ) : postsFailed ? (
                  <p role="alert" className="text-sm text-destructive">
                    Não foi possível carregar os posts. Recarregue a página para escolher outros.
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
        </Section>

        <Section title="Palavra-chave">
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
        </Section>

        <Section title="Resposta pública">
          <Field
            id="reply-0"
            label="O que responder no comentário"
            hint="Com mais de um texto, o sistema sorteia um a cada resposta."
            error={replyError}
          >
            <div className="space-y-2">
              {initialValues.publicReplies.map((_, index) => (
                <Input
                  key={index}
                  {...register(`publicReplies.${index}`)}
                  {...(index === 0
                    ? describedBy("reply-0", replyError)
                    : { "aria-label": `Outra resposta (${index + 1}), opcional` })}
                  placeholder={index === 0 ? "Te mandei no direct!" : "Outra resposta, opcional"}
                />
              ))}
            </div>
          </Field>
        </Section>

        <Section title="Mensagem no direct">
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
          <details className="text-sm">
            <summary className="cursor-pointer font-semibold">Rastreio do link (UTM)</summary>
            <div className="mt-3 grid gap-4 sm:grid-cols-3">
              <Field id="utmSource" label="Origem">
                <Input id="utmSource" {...register("utmSource")} />
              </Field>
              <Field id="utmMedium" label="Meio">
                <Input id="utmMedium" {...register("utmMedium")} />
              </Field>
              <Field id="utmCampaign" label="Campanha">
                <Input id="utmCampaign" {...register("utmCampaign")} placeholder="operis" />
              </Field>
            </div>
          </details>
        </Section>

        <Section title="Salvar">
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
                {field.value ? "Ativa: responde aos comentários" : "Pausada: não responde ninguém"}
              </label>
            )}
          />
          {data && !data.account && <Notice title="Conecte a conta do Instagram antes de salvar" />}
          <div className="flex gap-2">
            <Button type="submit" size="lg" disabled={save.isPending}>
              {save.isPending ? "Salvando" : "Salvar automação"}
            </Button>
            <LinkButton href="/posts" variant="outline">
              Cancelar
            </LinkButton>
          </div>
        </Section>
      </div>

      <div className="lg:sticky lg:top-6">
        <ConversationPreview
          account={data?.account?.username}
          keyword={values.keywords[0]}
          reply={values.publicReplies.find((reply) => reply.trim())}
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
    </form>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="space-y-4">
      <h2 className="border-b pb-2 text-lg font-bold tracking-tight">{title}</h2>
      {children}
    </section>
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
