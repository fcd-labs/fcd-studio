import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Changes,
  FcdSummary,
  Generated,
  ImportPreview,
  Label,
  LabelKind,
  PolicyEdit,
  Practical,
  RemoveKind,
  State,
} from './model';

/** The API of FCD-studio (contracts/studio-api.openapi.yaml), under /api. */
@Injectable({ providedIn: 'root' })
export class StudioApi {
  private http = inject(HttpClient);
  private base = '/api/v1/fcds';

  list(): Observable<FcdSummary[]> {
    return this.http.get<FcdSummary[]>(this.base);
  }

  create(id: string, title: string, owner: string | null): Observable<State> {
    return this.http.post<State>(this.base, { id, title, owner });
  }

  state(id: string): Observable<State> {
    return this.http.get<State>(`${this.base}/${id}`);
  }

  yaml(id: string): Observable<string> {
    return this.http.get(`${this.base}/${id}/yaml`, { responseType: 'text' });
  }

  practical(id: string): Observable<Practical> {
    return this.http.get<Practical>(`${this.base}/${id}/practical`);
  }

  factory(id: string, title: string | null, owner: string | null): Observable<State> {
    return this.http.put<State>(`${this.base}/${id}/factory`, { title, owner });
  }

  createPolicy(id: string, name: string, edit: PolicyEdit): Observable<State> {
    return this.http.post<State>(`${this.base}/${id}/policies`, { name, edit });
  }

  putPolicy(id: string, name: string, edit: PolicyEdit): Observable<State> {
    return this.http.put<State>(`${this.base}/${id}/policies/${name}`, edit);
  }

  /** One or more of one kind: all of them, or nothing (422) when one is still in use. */
  remove(id: string, kind: RemoveKind, names: string[]): Observable<State> {
    return this.http.post<State>(`${this.base}/${id}/delete`, { kind, names });
  }

  putLabel(id: string, kind: LabelKind, label: Label, create: boolean): Observable<State> {
    const body =
      kind === 'perspectives'
        ? { title: label.title, description: label.description ?? null }
        : kind === 'principles'
          ? { title: label.title, statement: label.statement ?? null }
          : kind === 'steps'
            ? { title: label.title, level: label.level ?? 'subProduct', backlog: !!label.backlog }
            : { title: label.title };
    return create
      ? this.http.post<State>(`${this.base}/${id}/${kind}`, { name: label.name, ...body })
      : this.http.put<State>(`${this.base}/${id}/${kind}/${label.name}`, body);
  }

  changes(id: string): Observable<Changes> {
    return this.http.get<Changes>(`${this.base}/${id}/changes`);
  }

  generate(id: string, version: string): Observable<Generated> {
    return this.http.post<Generated>(`${this.base}/${id}/generate`, { version });
  }

  /** F12 and F14: another name for a policy or a step. */
  rename(id: string, kind: 'policies' | 'steps', name: string, to: string): Observable<State> {
    return this.http.post<State>(`${this.base}/${id}/${kind}/${name}/rename`, { to });
  }

  convertGate(id: string, name: string): Observable<State> {
    return this.http.post<State>(`${this.base}/${id}/gates/${name}/convert`, {});
  }

  /** F9: a gate or a policy one place earlier (up) or later (down). */
  move(
    id: string,
    kind: 'gates' | 'policies',
    name: string,
    direction: 'up' | 'down',
  ): Observable<State> {
    return this.http.post<State>(`${this.base}/${id}/${kind}/${name}/move`, { direction });
  }

  previewUrl(id: string): string {
    return `${this.base}/${id}/preview/overview`;
  }

  plateUrl(id: string, file: string): string {
    return `${this.base}/${id}/plates/${file}`;
  }

  exportUrl(id: string): string {
    return `${this.base}/${id}/export`;
  }

  importPreview(id: string, yaml: string): Observable<ImportPreview> {
    return this.http.post<ImportPreview>(`${this.base}/${id}/import/preview`, yaml, {
      headers: { 'Content-Type': 'text/plain' },
    });
  }

  importApply(id: string, yaml: string, accept: string[], remove: string[]): Observable<State> {
    return this.http.post<State>(`${this.base}/${id}/import`, { yaml, accept, remove });
  }
}
