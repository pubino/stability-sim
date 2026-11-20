export interface Preset { name: string; reason?: string }
export type Orbit = [x: number, y: number][];
export interface Result {
  name: string;
  colors: number[];
  samples: number;
  indices: number[];
  paths: Orbit[];
  dt: number;
  matrix: number[][];
  multipliers: [real: number, imaginary: number, modulus: number][];
}
export interface Request { preset: string; samples: number }
export type Reply =
  | { type: "ready"; presets: Preset[] }
  | { type: "result"; result: Result }
  | { type: "failed"; message: string }
  | { type: "fatal" };
export interface WorkerScope {
  importScripts(url: string): void;
  location: Location;
  loadPyodide(options: { indexURL: string }): Promise<{
    FS: { writeFile(path: string, contents: string): void };
    loadPackage(name: "numpy"): Promise<void>;
    runPython(code: string): unknown;
  }>;
  onmessage: (event: MessageEvent<Request>) => void;
  postMessage(message: Reply): void;
}
