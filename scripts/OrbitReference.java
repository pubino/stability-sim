package astro.galaxy;

import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Random;
import java.util.StringJoiner;
import javax.swing.SwingUtilities;

/** Exports the original Fourier coefficients and runs the unchanged Java canvas. */
public final class OrbitReference extends StabCanv {
    @Override public void paint(Graphics graphics) {}

    private static Stability setup(String name) {
        Stability app = new Stability();
        app.init();
        app.gc = new OrbitReference();
        app.SELECTION.setSelectedItem(name);
        return app;
    }

    private static void catalog(Random random) {
        Stability choices = new Stability();
        choices.init();
        StringJoiner output = new StringJoiner(",", "[", "]");
        for (int index = 1; index < choices.SELECTION.getItemCount(); index++) {
            String name = (String) choices.SELECTION.getItemAt(index);
            Stability app = setup(name);
            random.setSeed(524);
            Data.M = Data.N = Data.K = 0;
            Data.init(name, app.n, app.G);
            String entry = "{\"name\":\"" + name + "\"";
            if (app.n < 2 || Data.N < app.n || Data.K < 2 ||
                Data.as == null || Data.ac == null || Data.bs == null || Data.bc == null) {
                output.add(entry + ",\"reason\":\"No complete Fourier paths in Java.\"}");
                continue;
            }
            StringJoiner colors = new StringJoiner(",", "[", "]");
            for (int i = 0; i < app.n; i++) colors.add("" + (Data.col[i].getRGB() & 0xFFFFFF));
            output.add(entry + ",\"colors\":" + colors
                + ",\"coefficients\":[" + matrix(Data.as, app.n) + "," + matrix(Data.ac, app.n)
                + "," + matrix(Data.bs, app.n) + "," + matrix(Data.bc, app.n) + "]}");
        }
        System.out.println(output);
    }

    private static String matrix(double[][] values, int count) {
        StringJoiner result = new StringJoiner(",", "[", "]");
        for (int i = 0; i < count; i++) result.add(Arrays.toString(values[i]));
        return result.toString();
    }

    private static void reference(String name, String samples, Random random) {
        Stability app = setup(name);
        random.setSeed(524L);
        Data.M = Data.N = Data.K = 0;
        app.WARP.setText(samples);
        app.actionPerformed(new ActionEvent(app.START, ActionEvent.ACTION_PERFORMED, "Start"));
        OrbitReference canvas = (OrbitReference) app.gc;
        canvas.timer.stop();
        System.out.println("{\"dt\":" + canvas.dt + ",\"paths\":["
            + matrix(canvas.pathx, canvas.n) + "," + matrix(canvas.pathy, canvas.n) + "]"
            + ",\"blocks\":[" + matrix(canvas.Lxx, 2 * canvas.n)
            + "," + matrix(canvas.Lxv, 2 * canvas.n)
            + "," + matrix(canvas.Lvx, 2 * canvas.n)
            + "," + matrix(canvas.Lvv, 2 * canvas.n) + "]}");
    }

    public static void main(String[] args) throws ReflectiveOperationException, InterruptedException {
        Field field = Class.forName("java.lang.Math$RandomNumberGeneratorHolder")
            .getDeclaredField("randomNumberGenerator");
        field.setAccessible(true);
        Random random = (Random) field.get(null);
        SwingUtilities.invokeAndWait(() -> {
            if (args[0].equals("catalog")) catalog(random);
            else reference(args[1], args[2], random);
        });
        System.exit(0);
    }
}
