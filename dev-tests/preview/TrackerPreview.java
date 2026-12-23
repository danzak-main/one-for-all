import java.io.File;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import settingshub.tracker.MiningTracker;
import settingshub.tracker.TrackerConfig;
import settingshub.tracker.TrackerHud;

public class TrackerPreview {
	public static void main(String[] a) throws Exception {
		ZipFile jar = new ZipFile(a[0]);
		MiningTracker t = MiningTracker.INSTANCE;
		TrackerConfig c = TrackerConfig.INSTANCE;
		t.onGain(c.goals::add);
		c.goals.set(MiningTracker.Resource.MITHRIL, 100_000);
		c.goals.set(MiningTracker.Resource.TITANIUM, 500);
		long now = 1_000_000;
		t.tick(now);
		for (int i = 0; i < 1500; i++) {
			now += 1000;
			if (i % 2 == 0) t.onSackAdded("Added items:\n  +38 Mithril (Mining Sack)\n  +1 Titanium (Mining Sack)", now);
			if (i % 5 == 0) t.onSackAdded("Added items:\n  +12 Diamond (Mining Sack)\n  +20 Gold Ingot (Mining Sack)\n  +17 Iron Ingot (Mining Sack)", now);
			if (i % 3 == 0) t.onSackAdded("Added items:\n  +240 Rough Ruby Gemstone (Gemstone Sack)\n  +4 Flawed Ruby Gemstone (Gemstone Sack)\n  +95 Rough Jade Gemstone (Gemstone Sack)\n  +60 Rough Onyx Gemstone (Gemstone Sack)", now);
			t.onPowder("Mithril", 40_000 + i * 31L, MiningTracker.PowderSource.SCOREBOARD, now);
			t.tick(now);
		}
		int w = 427, h = 260;
		PreviewDraw d = new PreviewDraw(jar, w, h, 3);
		PreviewMain.backdrop(d, w, h);
		int[] size = TrackerHud.size(d, t, c, now);
		d.g.translate(4, 40);
		TrackerHud.draw(d, t, c, now);
		d.finish();
		ImageIO.write(d.image, "png", new File(a[1]));
		System.out.println("box " + size[0] + "x" + size[1]);
	}
}
