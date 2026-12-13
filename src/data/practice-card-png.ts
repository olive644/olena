import type { Avatar } from "../domain/avatar";
import type { ProfileCover } from "../domain/profile-covers";
import type { PracticeXpEntry } from "../domain/practice-xp";
import {
  brandWidth,
  CARD_CREAM,
  CARD_INK,
  CARD_MUTED,
  CARD_WIDTH,
  canvasBlob,
  drawBrand,
  drawCoverPanel,
  loadImage,
} from "./profile-card-art";

const LIST_TOP = 572;
const ROW_HEIGHT = 150;
const BRAND_HEIGHT = 48;

/** Cartão de Práticas no desenho do cartão do perfil, como no app. */
export async function renderPracticeCard(input: {
  name: string;
  username: string;
  cover: ProfileCover;
  avatar: Avatar;
  title: string;
  rows: readonly (PracticeXpEntry & { label: string; roundsLabel: string })[];
}): Promise<Blob> {
  await document.fonts.ready;
  const canvas = document.createElement("canvas");
  canvas.width = CARD_WIDTH;
  canvas.height = LIST_TOP + input.rows.length * ROW_HEIGHT + 60 + BRAND_HEIGHT + 56;
  const context = canvas.getContext("2d");
  if (!context) throw new Error("canvas");
  context.fillStyle = CARD_CREAM;
  context.fillRect(0, 0, CARD_WIDTH, canvas.height);
  await drawCoverPanel(
    context,
    input.cover,
    input.avatar,
    { x: 32, y: 32, width: 656, height: 320 },
    300,
  );
  const write = (
    text: string,
    x: number,
    y: number,
    size: number,
    weight: number,
    color = CARD_INK,
    align: CanvasTextAlign = "left",
  ) => {
    context.font = `${weight} ${size}px Manrope, sans-serif`;
    context.fillStyle = color;
    context.textAlign = align;
    context.fillText(text, x, y);
  };
  let size = 48;
  do {
    context.font = `800 ${size--}px Manrope, sans-serif`;
  } while (context.measureText(input.name).width > CARD_WIDTH - 96 && size > 18);
  write(input.name, CARD_WIDTH / 2, 422, size + 1, 800, CARD_INK, "center");
  if (input.username)
    write(`@${input.username}`, CARD_WIDTH / 2, 464, 26, 600, CARD_MUTED, "center");
  write(input.title.toUpperCase(), CARD_WIDTH / 2, 540, 28, 900, CARD_INK, "center");
  for (const [index, row] of input.rows.entries()) {
    const top = LIST_TOP + index * ROW_HEIGHT;
    const icon = await loadImage(`/navigation-icons/paper/achievement-${row.subject}.svg`);
    context.drawImage(icon, 56, top + 15, 120, 120);
    write(row.label, 204, top + 68, 36, 800);
    write(row.roundsLabel, 204, top + 106, 24, 500, CARD_MUTED);
    write(`${row.xp} XP`, CARD_WIDTH - 56, top + 86, 40, 900, CARD_INK, "right");
    if (index < input.rows.length - 1) {
      context.fillStyle = "#E6DDC9";
      context.fillRect(56, top + ROW_HEIGHT - 1.5, CARD_WIDTH - 112, 3);
    }
  }
  context.textAlign = "left";
  await drawBrand(
    context,
    (CARD_WIDTH - brandWidth(BRAND_HEIGHT)) / 2,
    LIST_TOP + input.rows.length * ROW_HEIGHT + 60,
    BRAND_HEIGHT,
  );
  return canvasBlob(canvas);
}
