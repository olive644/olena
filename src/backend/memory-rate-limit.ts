/**
 * Freio em memória para rotas públicas que só calculam (Matemática, Inglês e onboarding). Não grava no banco, então não custa nada,
 * mas vale por instância da função: segura uma rajada de um endereço, não um ataque distribuído.
 */
export function createMemoryRateLimit(limit: number, windowMs: number, maxKeys = 5_000) {
  const seen = new Map<string, { bucket: number; count: number }>();
  return (key: string, now = Date.now()): boolean => {
    const bucket = Math.floor(now / windowMs);
    const saved = seen.get(key);
    if (saved?.bucket === bucket) return ++saved.count <= limit;
    if (!saved && seen.size >= maxKeys) {
      for (const [other, entry] of seen) if (entry.bucket !== bucket) seen.delete(other);
      // Cheio só de endereços desta janela: descarta o mais antigo, para a memória nunca crescer.
      if (seen.size >= maxKeys) seen.delete(seen.keys().next().value!);
    }
    seen.set(key, { bucket, count: 1 });
    return true;
  };
}
