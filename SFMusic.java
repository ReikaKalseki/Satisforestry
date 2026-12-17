package Reika.Satisforestry;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.io.Charsets;
import org.lwjgl.input.Keyboard;

import com.google.common.collect.HashBiMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

import Reika.DragonAPI.DragonAPICore;
import Reika.DragonAPI.Auxiliary.PopupWriter;
import Reika.DragonAPI.Exception.InstallationException;
import Reika.DragonAPI.IO.DirectResourceManager;
import Reika.DragonAPI.IO.ReikaFileReader;
import Reika.DragonAPI.Instantiable.Event.Client.PlayMusicEvent;
import Reika.DragonAPI.Instantiable.IO.CustomMusic;
import Reika.DragonAPI.Libraries.IO.ReikaSoundHelper;
import Reika.DragonAPI.Libraries.Java.ReikaJavaLibrary;
import Reika.DragonAPI.Libraries.Java.ReikaObfuscationHelper;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import paulscode.sound.SoundSystemConfig;
import paulscode.sound.StreamThread;

@SideOnly(Side.CLIENT)
public class SFMusic {

	public static final SFMusic instance = new SFMusic();

	private static final String potentialSupportMsg = "This file type can be supported with the use of the NotEnoughCodecs Mod. ";
	private static final String officialSiteMsg = "The mod can be downloaded from its official CurseForge page: https://www.curseforge.com/minecraft/mc-mods/notenoughcodecs/files";
	private static final String backportMsg = "To support this file type, you will need a backported version of a modern version for new filetype support: https://gregtech.overminddl1.com/openmods/codecs/NotEnoughCodecs/1.7.10-0.6/NotEnoughCodecs-1.7.10-0.6.jar";

	private int potentiallySupportedFiles = 0;
	private boolean requiresBackportedNEC = false;

	private final HashBiMap<String, SFMusicEntry> musicCache = HashBiMap.create();

	private SFMusicEntry currentMusic;

	private SFMusic() {

	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void playCustomMusic(ClientTickEvent evt) {
		if (!this.isLoaded())
			return;
		World world = Minecraft.getMinecraft().theWorld;
		if (world != null)
			this.tickMusicEngine(world);
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void overrideMusic(PlayMusicEvent evt) {
		if (!this.isLoaded())
			return;
		World world = Minecraft.getMinecraft().theWorld;
		EntityPlayer ep = Minecraft.getMinecraft().thePlayer;
		if (world != null && ep != null && Satisforestry.isPinkForest(world, MathHelper.floor_double(ep.posX), MathHelper.floor_double(ep.posZ)))
			evt.setCanceled(true);
	}

	/*
	@SubscribeEvent
	@SideOnly(Side.CLIENT)
	public void addMusicCodecs(SoundSetupEvent evt) {
		loadCodecs();
	}

	private void loadCodecs() {
		try {
			SoundSystemConfig.setCodec("mp3", CodecJLayerMP3.class);
		}
		catch (SoundSystemException e) {
			throw new RegistrationException(Satisforestry.instance, "Could not register music codecs!", e);
		}
	}*/

	public void loadMusic(String path) {
		if (path.equalsIgnoreCase("<steam>")) {
			this.tryLoadOSTFromSteam();
		}
		else {
			File folder = new File(path);
			if (folder.exists() && folder.isDirectory()) {
				this.processOSTFolder(folder);
			}
			else {
				throw new InstallationException(Satisforestry.instance, "Specified OST folder does not exist @ "+path);
			}
		}
		if (potentiallySupportedFiles > 0) {
			String msg = potentiallySupportedFiles+" SF OST files were not a supported type, but can be loaded with the NotEnoughCodecs Mod.";
			if (requiresBackportedNEC) {
				msg = msg+" To support their file type, you will need a backported copy of a modern version.";
			}
			msg = msg+" See the log file for more information.";
			PopupWriter.instance.addMessage(msg);
		}
	}

	private void tryLoadOSTFromSteam() {
		HashSet<File> steamPaths = new HashSet();

		try {
			String os = System.getProperty("os.name").toLowerCase();
			String home = System.getProperty("user.home");
			if (os.contains("win")) {
				Process p = new ProcessBuilder("reg", "query", "HKCU\\Software\\Valve\\Steam", "/v", "SteamPath").start();
				try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
					String line;
					while ((line = r.readLine()) != null) {
						if (line.contains("SteamPath")) {
							steamPaths.add(new File(line.split("REG_SZ")[1].trim()));
						}
					}
				}
				steamPaths.add(new File("c:/program files (x86)/steam"));
			}
			else if (os.contains("mac")) {
				steamPaths.add(new File(home, "Library/Application Support/Steam"));
			}
			else {
				steamPaths.add(new File(home, ".local/share/Steam"));
				steamPaths.add(new File(home, ".steam/steam"));
			}

			if (!steamPaths.isEmpty()) {
				Set<File> libraries = new LinkedHashSet();
				Pattern pathPattern = Pattern.compile("\"path\"\\s+\"([^\"]+)\"");
				for (File root : steamPaths) {
					if (!root.isDirectory())
						continue;
					libraries.add(root);
					File vdf = new File(root, "steamapps/libraryfolders.vdf");
					if (vdf.isFile()) {
						String content = new String(Files.readAllBytes(vdf.toPath()), Charsets.UTF_8);
						Matcher m = pathPattern.matcher(content);
						while (m.find())
							libraries.add(new File(m.group(1).replace("\\\\", "\\")));
					}
				}

				if (!libraries.isEmpty()) {
					Pattern dirPattern = Pattern.compile("\"installdir\"\\s+\"([^\"]+)\"");
					for (File lib : libraries) {
						File manifest = new File(lib, "steamapps/appmanifest_2873550.acf");
						if (manifest.isFile()) {
							String content = new String(Files.readAllBytes(manifest.toPath()), Charsets.UTF_8);
							Matcher m = dirPattern.matcher(content);
							if (m.find()) {
								for (String sub : new String[] {"steamapps/music/", "steamapps/common/"}) {
									File dir = new File(lib, sub + m.group(1));
									if (dir.isDirectory()) {
										Satisforestry.logger.log("Successfully parsed steam metadata for Satisfactory OST: "+dir);
										File actual = new File(dir, "Satisfactory Soundtrack FLAC/Satisfactory OST/FLAC");
										if (actual.isDirectory() && this.processOSTFolder(actual)) {
											actual = new File(dir, "Satisfactory Soundtrack FLAC/Satisfactory OST Ambient Works/FLAC");
											if (actual.isDirectory())
												this.processOSTFolder(actual);
											return;
										}
										actual = new File(dir, "Satisfactory Soundtrack MP3/Satisfactory OST/MP3");
										if (actual.isDirectory() && this.processOSTFolder(dir)) {
											actual = new File(dir, "Satisfactory Soundtrack MP3/Satisfactory OST Ambient Works/MP3");
											if (actual.isDirectory())
												this.processOSTFolder(actual);
											return;
										}
									}
								}
							}
						}
					}
				}
			}
		}
		catch (Exception e) {
			e.printStackTrace();
		}
		Satisforestry.logger.logError("Failed to parse steam metadata for Satisfactory OST");
	}

	private boolean processOSTFolder(File folder) {
		Satisforestry.logger.log("Loading SF OST from "+folder.getAbsolutePath());
		int amt = 0;
		for (DayQuadrant d : DayQuadrant.list) {
			File f = new File(folder, d.name().toLowerCase(Locale.ENGLISH));
			if (f.exists() && f.isDirectory()) {
				amt += this.loadTracks(f, d);
			}
		}
		File all = new File(folder, "all");
		if (all.exists() && all.isDirectory()) {
			amt += this.loadTracks(all, DayQuadrant.list);
		}
		if (amt == 0) { //try loose
			amt += this.loadTracks(folder, f0 -> this.determineQuadrantByOSTName(f0));
		}

		if (amt == 0) {
			Satisforestry.logger.logError("Failed to find any tracks!");
		}
		else {
			Satisforestry.logger.log("Finished loading "+amt+" tracks.");
		}
		return amt > 0;
	}

	private DayQuadrant[] determineQuadrantByOSTName(File f0) {
		switch(ReikaFileReader.getFileNameNoExtension(f0, false, false).replaceFirst("^\\d+", "").trim().toLowerCase(Locale.ENGLISH)) {
			case "pygmalion effect":
			case "northern forest":
			case "peltzman effect":
			case "zeigarnik effect":
			case "dunning-kruger effect":
			case "c-parks effect":
			case "ringelmann effect":
			case "nostalgium":
			case "hyperfocus":
			case "menew":
			case "beneath the waves": //ambient track
			case "celestial": //ambient track
			case "a brief moment": //ambient track
			case "motion in the clouds": //ambient track
			case "particles": //ambient track
				return DayQuadrant.sunny;
			case "ficsit inc.":
			case "massage-2(ab) b":
			case "grass fields":
			case "fan effect":
			case "foreign flora": //ambient track
			case "serene machine": //ambient track
			case "deep breaths": //ambient track
			case "distant memory": //ambient track
			case "akycha system": //ambient track
				return new DayQuadrant[] {DayQuadrant.MORNING};
			case "caverns":
			case "sirocco":
			case "pink forest":
				return DayQuadrant.dark;
			case "dispersion":
			case "blue crater":
			case "erosion":
			case "connecting": //ambient track
			case "underground passage": //ambient track
			case "ada's dream i": //night track
			case "ultraviolet": //night track
			case "calculations": //night track
				return new DayQuadrant[] {DayQuadrant.EVENING};
			case "silva":
			case "dune desert":
			case "small caves":
			case "perilous caves":
			case "aurora borealis": //night track
			case "harmonoia": //night track
			case "ada's dream ii": //night track
			case "post tenebras": //night track
			case "neo pangaea": //night track
				return new DayQuadrant[] {DayQuadrant.NIGHT};
			case "rocky desert":
			case "crespi effect":
				return new DayQuadrant[] {DayQuadrant.DAY};
			case "tier 1": //too situational
			case "de-orbit":
				return null;
		}
		return DayQuadrant.list;
	}

	public boolean isLoaded() {
		return !musicCache.isEmpty();
	}

	private int loadTracks(File f0, DayQuadrant... set) {
		return this.loadTracks(f0, f -> set);
	}

	private int loadTracks(File f0, Function<File, DayQuadrant[]> filter) {
		int ret = 0;
		for (File f : f0.listFiles()) {
			if (f.isDirectory()) {
				ret += this.loadTracks(f, filter);
				continue;
			}
			MusicSupport type = this.isMusicFile(f);
			if (type == MusicSupport.SUPPORTED) {
				try {
					String path = f.getCanonicalPath();
					ret++;
					DayQuadrant[] arr = filter.apply(f);
					if (arr != null) {
						for (DayQuadrant d : arr) {
							d.addTrack(path);
							Satisforestry.logger.log("Loaded track "+f+" to time "+d);
						}
					}
				}
				catch (IOException e) {
					Satisforestry.logger.logError("Failed to load track "+f+": ");
					e.printStackTrace();
				}
			}
			else {
				Satisforestry.logger.logError("Track "+f+" is not a recognized audio file!");
				if (type == MusicSupport.MP3 || type == MusicSupport.FLAC) {
					potentiallySupportedFiles++;
					boolean official = type == MusicSupport.MP3 || !MinecraftForge.MC_VERSION.startsWith("1.7");
					if (!official)
						requiresBackportedNEC = true;
					String msg = potentialSupportMsg;
					if (official) {
						msg = msg+" "+officialSiteMsg;
					}
					else {
						msg = msg+" "+backportMsg;
					}
					Satisforestry.logger.log(msg);
				}
			}
		}
		return ret;
	}

	private MusicSupport isMusicFile(File f) {
		String n = f.getName();
		String ext = n.substring(n.lastIndexOf('.')+1).toLowerCase(Locale.ENGLISH);
		if (SoundSystemConfig.getCodec(f.getName()) != null)
			return MusicSupport.SUPPORTED;
		else if (ext.equals("flac"))
			return MusicSupport.FLAC;
		else if (ext.equals("mp3"))
			return MusicSupport.MP3;
		else
			return MusicSupport.UNSUPPORTED;
	}

	public void tickMusicEngine(World world) {
		if (Minecraft.getMinecraft().gameSettings.getSoundLevel(SFClient.sfCategory) <= 0)
			return;
		EntityPlayer ep = Minecraft.getMinecraft().thePlayer;
		if (ep == null)
			return;
		if (!Satisforestry.isPinkForest(world, MathHelper.floor_double(ep.posX), MathHelper.floor_double(ep.posZ))) {
			if (currentMusic != null)
				currentMusic.fadeOut(40);
			return;
		}
		SoundHandler sh = Minecraft.getMinecraft().getSoundHandler();
		StreamThread th = ReikaSoundHelper.getStreamingThread(sh);
		if (th == null || !th.isAlive()) {
			sh.stopSounds();
			ReikaSoundHelper.restartStreamingSystem(sh);
		}
		DayQuadrant dq = DayQuadrant.getByTime(world.getWorldTime());
		if (currentMusic != null) {
			if (ReikaObfuscationHelper.isDeObfEnvironment() && Keyboard.isKeyDown(Keyboard.KEY_END)) {
				sh.stopSound(currentMusic);
				return;
			}
			else if (dq != null && !dq.tracks.contains(currentMusic)) {
				currentMusic.fadeOut(200);
			}
		}
		if (currentMusic != null && sh.isSoundPlaying(currentMusic) && !currentMusic.isDonePlaying()) {
			return;
		}
		currentMusic = dq == null ? null : ReikaJavaLibrary.getRandomListEntry(DragonAPICore.rand, dq.tracks);
		if (currentMusic != null)
			currentMusic.play(sh, 0);
	}

	private SFMusicEntry getOrCreateMusic(String path) {
		SFMusicEntry ret = musicCache.get(path);
		if (ret == null) {
			ret = new SFMusicEntry(path);
			musicCache.put(path, ret);
		}
		return ret;
	}

	private static enum MusicSupport {
		SUPPORTED,
		MP3,
		FLAC,
		UNSUPPORTED;
	}

	public static enum DayQuadrant {
		MORNING(0),
		DAY(6000, 4000),
		EVENING(12000),
		NIGHT(18000, 4000);

		private static final DayQuadrant[] list = values();
		private static final DayQuadrant[] sunny = new DayQuadrant[] {MORNING, DAY};
		private static final DayQuadrant[] dark = new DayQuadrant[] {EVENING, NIGHT};

		private static final long DEFAULT_WINDOW = 1500;

		private final long baseTime;
		private final long timeWindow;

		private final ArrayList<SFMusicEntry> tracks = new ArrayList();

		private DayQuadrant(long time) {
			this(time, DayQuadrant.DEFAULT_WINDOW);
		}

		private DayQuadrant(long time, long window) {
			baseTime = time;
			timeWindow = window;
		}

		public static DayQuadrant getByTime(long time) {
			time = time%24000;
			/*
			if (time < 3000 || time >= 21000) {
				return MORNING;
			}
			else if (time < 9000) {
				return DAY;
			}
			else if (time < 15000) {
				return EVENING;
			}
			else {
				return NIGHT;
			}*/
			for (DayQuadrant dq : list) {
				long difference = time%24000-dq.baseTime;
				while (difference < -12000)
					difference += 24000;
				while (difference > 12000)
					difference -= 24000;
				difference = Math.abs(difference);
				//ReikaJavaLibrary.pConsole(time%24000+", "+dq.baseTime+", "+difference);
				if (difference <= dq.timeWindow)
					return dq;
			}
			return null;
		}

		public void addTrack(String path) throws IOException {
			SFMusicEntry mus = instance.getOrCreateMusic(path);
			DirectResourceManager.getInstance().registerCustomPath(mus.path, SFClient.sfCategory, true);
			tracks.add(mus);
		}
	}

	private static class SFMusicEntry extends CustomMusic {

		public SFMusicEntry(String path) {
			super(path);
		}

	}

}
