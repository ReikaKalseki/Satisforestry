package Reika.Satisforestry.Render;

import net.minecraftforge.client.model.ModelFormatException;

import Reika.DragonAPI.Base.ObjModelBase;
import Reika.Satisforestry.Satisforestry;


public class ModelSFMiner extends ObjModelBase {

	public ModelSFMiner(String path) throws ModelFormatException {
		super("SF Miner", Satisforestry.class.getResourceAsStream(path));
	}

	public void drawChassis() {
		this.draw("base");
	}

	public void drawDrill() {
		this.draw("drill");
	}

	public void drawLightbar(int c) {
		this.draw("lightbar", 240, c);
	}

}
