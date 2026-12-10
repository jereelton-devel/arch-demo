import { Injectable, Pipe, PipeTransform, inject } from '@angular/core';
import ptBR from './pt-BR.json';

export type Messages = Record<string, string>;

/**
 * Texts of the Banco Demo app, one file per language (i18n/<locale>.json); no text fixed in the templates. pt-BR
 * only for now. A missing key shows the key itself (easy to spot).
 */
@Injectable({ providedIn: 'root' })
export class I18n {
  private messages: Messages = ptBR;

  t(key: string, params?: Record<string, string | number | null | undefined>): string {
    const text = this.messages[key] ?? key;
    return params ? text.replace(/\{(\w+)\}/g, (_, name) => String(params[name] ?? '')) : text;
  }

  has(key: string): boolean {
    return key in this.messages;
  }
}

/** {{ 'key' | t }} or {{ 'key' | t: { name: value } }} */
@Pipe({ name: 't' })
export class TPipe implements PipeTransform {
  private readonly i18n = inject(I18n);

  transform(key: string, params?: Record<string, string | number | null | undefined>): string {
    return this.i18n.t(key, params);
  }
}
