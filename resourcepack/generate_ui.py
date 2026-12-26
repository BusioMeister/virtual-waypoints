from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).parent / "pack/assets/minecraft/textures/gui/sprites/widget"
BLACK = (8, 13, 10, 255)
PANEL = (22, 31, 24, 232)
PANEL_HOVER = (28, 91, 48, 246)
PANEL_DISABLED = (37, 42, 37, 224)
BRASS = (145, 119, 53, 255)
BRASS_LIGHT = (224, 188, 86, 255)
MUTED = (96, 103, 94, 255)


def button(path: Path, fill, accent):
    image = Image.new("RGBA", (200, 20), fill)
    draw = ImageDraw.Draw(image)
    # Pixel-crisp dark frame and inset cartography-gold rule.
    draw.rectangle((0, 0, 199, 19), outline=BLACK)
    draw.rectangle((1, 1, 198, 18), outline=accent)
    draw.line((4, 3, 195, 3), fill=tuple(min(255, channel + 16) for channel in fill[:3]) + (fill[3],))
    draw.rectangle((2, 2, 3, 17), fill=BLACK)
    draw.rectangle((196, 2, 197, 17), fill=BLACK)
    image.save(path)


def text_field(path: Path, fill, accent):
    image = Image.new("RGBA", (200, 20), fill)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 199, 19), fill=BLACK)
    draw.rectangle((1, 1, 198, 18), fill=accent)
    draw.rectangle((2, 2, 197, 17), fill=fill)
    image.save(path)


def main():
    ROOT.mkdir(parents=True, exist_ok=True)
    button(ROOT / "button.png", PANEL, BRASS)
    button(ROOT / "button_highlighted.png", PANEL_HOVER, BRASS_LIGHT)
    button(ROOT / "button_disabled.png", PANEL_DISABLED, MUTED)
    text_field(ROOT / "text_field.png", PANEL, BRASS)
    text_field(ROOT / "text_field_highlighted.png", (29, 42, 31, 242), BRASS_LIGHT)

    button_meta = """{
  "gui": {
    "scaling": {
      "type": "nine_slice",
      "width": 200,
      "height": 20,
      "border": 3
    }
  }
}
"""
    field_meta = button_meta.replace('"border": 3', '"border": 1')
    (ROOT / "button.png.mcmeta").write_text(button_meta, encoding="utf-8")
    (ROOT / "button_highlighted.png.mcmeta").write_text(button_meta, encoding="utf-8")
    (ROOT / "button_disabled.png.mcmeta").write_text(field_meta, encoding="utf-8")
    (ROOT / "text_field.png.mcmeta").write_text(field_meta, encoding="utf-8")
    (ROOT / "text_field_highlighted.png.mcmeta").write_text(field_meta, encoding="utf-8")
    print(ROOT)


if __name__ == "__main__":
    main()
