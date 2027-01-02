import { z } from "zod";

const revision = z.string().min(1).describe("Latest revision from recorder_status, camera or recording");
const position = z.number().min(0).max(1).describe("Lens position from nearest (0) to farthest (1)");

export const cameraInput = z.strictObject({
  revision,
  command: z.discriminatedUnion("action", [
    z.strictObject({ action: z.literal("open") }),
    z.strictObject({ action: z.literal("close") }),
    z.strictObject({ action: z.literal("lens"), camera: z.string().min(1).describe("Camera ID from cameras") }),
    z.strictObject({ action: z.literal("zoom"), zoom: z.number().positive() }),
    z.strictObject({ action: z.literal("focus"), locked: z.boolean(), position: position.optional() })
      .refine(input => input.locked || input.position === undefined, "A manual position requires locked=true."),
  ]),
});

export const recordingInput = z.strictObject({
  revision,
  action: z.enum(["start", "pause", "resume", "stop"]),
});

export type RecorderCommand = z.infer<typeof recordingInput> |
  ({ revision: string } & z.infer<typeof cameraInput>["command"]);

export const recorderStatus = z.object({
  revision: z.string().min(1),
  state: z.enum(["closed", "opening", "idle", "recording", "saving", "paused"]),
  ready: z.boolean(),
  elapsed: z.number().nonnegative(),
  camera: z.string().optional(),
  cameras: z.array(z.object({ id: z.string(), label: z.string(), front: z.boolean() })).optional(),
  microphone: z.string().optional(),
  audioEnabled: z.boolean().optional(),
  scene: z.string().optional(),
  zoom: z.number().positive().optional(),
  zoomRange: z.array(z.number().positive()).length(2).optional(),
  focusLockSupported: z.boolean().optional(),
  manualFocusSupported: z.boolean().optional(),
  locked: z.boolean().optional(),
  position: position.optional(),
  take: z.object({
    name: z.string().nullable(),
    sourceIDs: z.array(z.string()),
    duration: z.number().nonnegative(),
    complete: z.boolean(),
  }).optional(),
});
