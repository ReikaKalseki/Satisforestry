package Reika.Satisforestry.Render;

import net.minecraftforge.client.model.ModelFormatException;

import Reika.DragonAPI.Base.ObjModelBase;
import Reika.Satisforestry.Satisforestry;


public class ModelSFFrackerAux extends ObjModelBase {

	public ModelSFFrackerAux(String path) throws ModelFormatException {
		super("SF Fracker Aux", Satisforestry.class.getResourceAsStream(path));
	}

	public void render() {
		this.draw("ThumperNode");
	}

}
