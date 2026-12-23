import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.io.IOException;

/**
 * Shows what {@link Draw2D} and {@link Image24} can draw besides plain lines and boxes. With a file
 * name as argument it writes a PNG instead of opening a window.
 */
public class PreviewDraw2D extends JComponent {

    private static final int SCALE = 2;

    private final DrawArea area = new DrawArea(400, 230);

    public static void main(String[] args) throws IOException {
        PreviewDraw2D preview = new PreviewDraw2D();
        if (args.length > 0) {
            ImageIO.write(preview.area.image, "png", new File(args[0]));
            return;
        }
        JFrame frame = new JFrame("Preview");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.add(preview);
        frame.pack();
        frame.setLocationByPlatform(true);
        frame.setVisible(true);
    }

    private PreviewDraw2D() {
        setPreferredSize(new Dimension(area.width * SCALE, area.height * SCALE));
        area.bind();
        Draw2D.fillGradientCorners(0, 0, area.width, area.height, 0x3b4a38, 0x2c3a4a, 0x4a3f2b, 0x232323, 256);

        // Gradients: down, across, four corners, round, and fading to nothing.
        Draw2D.fillGradientY(10, 10, 70, 50, 0xd9b36c, 0x5a3a12);
        Draw2D.fillGradientX(90, 10, 70, 50, 0x8c1111, 0x111a8c);
        Draw2D.fillGradientCorners(170, 10, 70, 50, 0xff4040, 0x40ff40, 0x4040ff, 0xffff40, 256);
        Draw2D.fillGradientRadial(285, 35, 25, 0xfff6c8, 256, 0xc06010, 256);
        Draw2D.fillGradientX(320, 10, 70, 50, 0xffffff, 256, 0xffffff, 0);

        // A panel: shadow, rounded gradient box, outline, and a highlight along the top.
        Draw2D.drawShadow(20, 80, 150, 80, 8, 12, 0x000000, 160);
        Draw2D.fillRoundRect(20, 80, 150, 80, 8, 0x6b5a45, 0x3a3026, 256);
        Draw2D.drawRoundRect(20, 80, 150, 80, 8, 0xb59b6a, 256);
        Draw2D.pushBounds(21, 81, 169, 159);
        Draw2D.fillGradientY(27, 81, 136, 30, 0xffffff, 60, 0xffffff, 0);
        Draw2D.addGlow(150, 100, 40, 0xffa040, 160);
        Draw2D.popBounds();

        // Circles and lines with smooth edges, next to the original jagged line.
        Draw2D.fillCircle(210, 105, 20, 0x3f7fbf, 256);
        Draw2D.drawCircle(210, 105, 24, 0xffffff, 200);
        for (int i = 0; i <= 6; i++) {
            Draw2D.drawLineSmooth(250, 80, 310, 80 + (i * 12), 0xffffff, 256);
            Draw2D.drawLine(325, 80, 385, 80 + (i * 12), 0xffffff);
        }

        // Light added to the background instead of painted over it.
        Draw2D.addRect(190, 145, 60, 20, 0x404000, 256);
        Draw2D.addGlow(290, 180, 25, 0x60a0ff, 256);

        // One sprite: as it is, twice the size, tinted, grey, outlined, mirrored and upside down.
        Image24 sprite = sword();
        area.bind();
        sprite.draw(20, 190);
        sprite.drawScaled(50, 180, 48, 48, 256);
        sprite.drawTinted(110, 190, 0xff0000, 128);
        sprite.toGreyscale().draw(140, 190);
        sprite.withOutline(0xffff00).draw(170, 190);
        sprite.flipHorizontally();
        sprite.draw(200, 190);
        sprite.flipVertically();
        sprite.draw(230, 190);
    }

    private static Image24 sword() {
        Image24 image = new Image24(24, 24);
        image.bind();
        for (int i = 0; i < 3; i++) {
            Draw2D.drawLine(4 + i, 18, 19 + i, 3, (i == 1) ? 0xf0f0f8 : 0x9aa0b0);
        }
        Draw2D.drawLine(3, 13, 10, 20, 0xc9a227);
        Draw2D.drawLine(1, 21, 4, 18, 0x7a4a1c);
        Draw2D.drawLine(2, 22, 5, 19, 0x7a4a1c);
        return image;
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.drawImage(area.image, 0, 0, area.width * SCALE, area.height * SCALE, null);
    }

}
