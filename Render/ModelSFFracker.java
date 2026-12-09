package Reika.Satisforestry.Render;

import org.lwjgl.opengl.GL11;

import net.minecraftforge.client.model.ModelFormatException;
import net.minecraftforge.client.model.obj.GroupObject;

import Reika.DragonAPI.Base.ObjModelBase;
import Reika.Satisforestry.Satisforestry;
import Reika.Satisforestry.Miner.TileFrackingPressurizer.Thumper;


public class ModelSFFracker extends ObjModelBase {

	private final GroupObject[] thumpers = new GroupObject[4];
	private final GroupObject[] vents = new GroupObject[4];

	public ModelSFFracker(String path) throws ModelFormatException {
		super("SF Fracker", Satisforestry.class.getResourceAsStream(path));

		thumpers[0] = this.getObject("ThumperRod");
		thumpers[1] = this.getObject("ThumperRod2");
		thumpers[2] = this.getObject("ThumperRod3");
		thumpers[3] = this.getObject("ThumperRod4");
		vents[0] = this.getObject("ThumperVent");
		vents[1] = this.getObject("ThumperVent2");
		vents[2] = this.getObject("ThumperVent3");
		vents[3] = this.getObject("ThumperVent4");
	}

	public void drawChassis(double ventExt) {
		this.draw("ThumperBody");
		int[][] ventOffsets = new int[4][2];
		ventOffsets[2][0] = 1;
		ventOffsets[2][1] = 0;
		ventOffsets[0][0] = -1;
		ventOffsets[0][1] = 0;
		ventOffsets[1][0] = 0;
		ventOffsets[1][1] = 1;
		ventOffsets[3][0] = 0;
		ventOffsets[3][1] = -1;
		for (int i = 0; i < vents.length; i++) {
			GL11.glPushMatrix();
			GL11.glTranslated(ventExt*0.125*ventOffsets[i][0], ventExt*0.125, ventExt*0.125*ventOffsets[i][1]);
			vents[i].render();
			GL11.glPopMatrix();
		}
	}

	public void drawThumper(Thumper t) {
		if (thumpers[t.index] == null)
			return;
		GL11.glPushMatrix();
		GL11.glTranslated(0, t.getRenderPosition()*1.5, 0);
		thumpers[t.index].render();
		GL11.glPopMatrix();
	}

	public void renderThumpers() {
		for (GroupObject go : thumpers)
			go.render();
	}

	public void drawLightbar(int c) {
		this.draw("ThumperLightbar", 240, c);
	}

}
