/** Bounded, serialized edits for the active editor only. A previous editor's
 * already-submitted RPC cannot be canceled by JS; queued edits are discarded.
 * Never store or log text from an editor; queued actions are transient key taps. */
export interface EditorSink {
  insert(text: string): Promise<boolean>;
  backspace(): Promise<boolean>;
  enter(): Promise<boolean>;
  left(): Promise<boolean>;
  right(): Promise<boolean>;
}
export class SessionQueue {
  private generation: number = 0;
  private pending: number = 0;
  private tail: Promise<void> = Promise.resolve();
  private sink: EditorSink | undefined = undefined;
  private shown: boolean = false;
  bind(sink: EditorSink): void {
    this.generation++;
    this.sink = sink;
    this.pending = 0;
    this.tail = Promise.resolve();
  }
  setVisible(shown: boolean): void {
    if (this.shown === shown) return;
    this.shown = shown;
    if (!shown) { this.generation++; this.pending = 0; this.tail = Promise.resolve(); }
  }
  unbind(): void {
    this.setVisible(false);
    this.generation++;
    this.pending = 0;
    this.tail = Promise.resolve();
    this.sink = undefined;
  }
  enqueue(action: (sink: EditorSink) => Promise<boolean>): boolean {
    if (!this.shown || !this.sink || this.pending >= 64) return false;
    const generation: number = this.generation;
    const sink: EditorSink = this.sink;
    this.pending++;
    this.tail = this.tail.then(async () => {
      if (generation !== this.generation || !this.shown || sink !== this.sink) return;
      try { await action(sink); } catch (_) { /* failed editor RPC: no logging or retry */ }
    }).then(() => { if (generation === this.generation) this.pending--; });
    return true;
  }
  drain(): Promise<void> { return this.tail; }
}
