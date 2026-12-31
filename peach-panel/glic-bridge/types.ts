// Minimal typed subset of Chromium 161's chrome/browser/resources/glic/glic_api/glic_api.ts
// that peach-panel/app consumes. Keep aligned with peach-core/glic-host.

export interface AnnotatedPageData {
  annotatedPageContent?: ArrayBuffer;
  metadata?: {
    frameMetadata?: Array<{ url?: string; title?: string }>;
  };
}

export interface CreateSkillRequest {
  name: string;
  prompt: string;
}

export interface GlicBrowserHost {
  getContextFromFocusedTab?(options: {
    annotatedPageContent?: boolean;
    viewportScreenshot?: boolean;
  }): Promise<{
    annotatedPageData?: AnnotatedPageData;
  }>;
  createSkill?(request: CreateSkillRequest): Promise<boolean>;
}

export interface GlicHostConnection {
  connected: boolean;
  host: GlicBrowserHost | null;
}
