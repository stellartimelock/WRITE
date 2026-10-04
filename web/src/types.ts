export interface Document {
  id: string;
  name: string;
  content: string;
  createdAt: number;
  updatedAt: number;
  fileHandle?: FileSystemFileHandle;
}

export interface SaveRoot {
  directoryHandle: FileSystemDirectoryHandle;
  path: string;
}

export type ViewMode = 'editor' | 'welcome';
