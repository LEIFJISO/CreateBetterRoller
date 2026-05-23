package com.helloluckyhuang.betterroller.ponder;

import com.helloluckyhuang.betterroller.registry.ModItems;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.actors.roller.RollerBlockEntity;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.ParrotElement;
import net.createmod.ponder.api.element.ParrotPose;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

public class BetterRollerPonderScenes {
    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.addStoryBoard(ModItems.EMPTY_ROLLER_BLUEPRINT.getId(), "roadbed_ponder_1",
                BetterRollerPonderScenes::roadbedBlueprint, AllCreatePonderTags.TRAIN_RELATED);
        helper.addStoryBoard(ModItems.ROLLER_BLUEPRINT.getId(), "roadbed_ponder_1",
                BetterRollerPonderScenes::roadbedBlueprint, AllCreatePonderTags.TRAIN_RELATED);
    }

    public static void roadbedBlueprint(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("roller_blueprint_roadbed", "Saving Roadbeds for Roller Blueprints");
        scene.configureBasePlate(0, 0, 16);
        scene.scaleSceneView(.45f);
        scene.setSceneOffsetY(-1);
        scene.showBasePlate();
        scene.idle(10);

        Selection roadbed = util.select().fromTo(2, 1, 5, 12, 7, 11);
        Selection roadSurface = util.select().fromTo(2, 8, 5, 12, 8, 11);
        Selection startHill = util.select().fromTo(0, 1, 1, 1, 8, 15);
        Selection train = util.select().fromTo(0, 9, 4, 3, 11, 9);
        Selection route = util.select().fromTo(12, 1, 0, 32, 10, 16);

        scene.world().toggleControls(new BlockPos(2, 10 ,8));

        scene.world().showSection(roadbed, Direction.DOWN);
        scene.overlay().showControls(util.vector().topOf(7, 8, 8), Pointing.DOWN, 50)
                .withItem(new ItemStack(ModItems.EMPTY_ROLLER_BLUEPRINT.get()));
        scene.overlay().showText(70)
                .pointAt(util.vector().topOf(7, 2, 8))
                .text("Empty Roller Blueprints can be written into paving patterns for Mechanical Rollers")
                .placeNearTarget();
        scene.idle(80);

        scene.overlay().showText(70)
                .pointAt(util.vector().topOf(7, 2, 8))
                .text("Try to avoid having rotatable blocks such as stairs in the structure.")
                .placeNearTarget();
        scene.overlay()
                .showControls(util.vector().topOf(7, 8, 7), Pointing.DOWN, 70)
                .withItem(new ItemStack(Blocks.OAK_STAIRS.asItem()))
                .showing(AllIcons.I_DISABLE);
        scene.idle(80);

        scene.overlay().showControls(util.vector().topOf(7, 5, 8), Pointing.DOWN, 60)
                .withItem(new ItemStack(ModItems.ROLLER_BLUEPRINT_AND_QUILL.get()));
        scene.overlay().showText(80)
                .pointAt(util.vector().topOf(7, 3, 8))
                .text("Use the Roller Blueprint and Pen to select the two corner points of the structure to be printed.")
                .placeNearTarget();
        scene.overlay().showOutline(PonderPalette.BLUE, "", roadbed, 170);
        scene.idle(90);

        scene.overlay().showOutlineWithText(roadSurface, 70)
                .attachKeyFrame()
                .colored(PonderPalette.GREEN)
                .text("Then select the road surface position.")
                .placeNearTarget();
        scene.idle(100);

        scene.overlay().showOutlineWithText(roadbed, 90)
                .colored(PonderPalette.BLUE)
                .text("The longest side of the saved structure becomes the Roller's extension direction")
                .placeNearTarget();
        scene.idle(100);

        scene.world().hideSection(roadbed, Direction.UP);
        scene.idle(20);

        scene.world().showSection(roadSurface, Direction.DOWN);
        scene.world().showSection(startHill, Direction.DOWN);
        var trainLink = scene.world().showIndependentSection(train, Direction.DOWN);
        scene.overlay().showControls(util.vector().topOf(3, 9, 6), Pointing.DOWN, 50)
                .withItem(new ItemStack(ModItems.ROLLER_BLUEPRINT.get()));
        ElementLink<ParrotElement> birb =
                scene.special().createBirb(
                        util.vector().centerOf(1, 10 ,8),
                        ParrotPose.FacePointOfInterestPose::new
                );
        scene.special().movePointOfInterest(util.grid().at(15, 10, 8));
        scene.overlay().showText(80)
                .attachKeyFrame()
                .pointAt(util.vector().topOf(3, 9, 6))
                .text("Put the finished Roller Blueprint into a Roller filter slot to print the saved roadbed")
                .placeNearTarget();
        scene.idle(90);

        for (int i = 0; i < 5; i++)
            scene.world().modifyBlockEntity(new BlockPos(3, 9, 6 + i), RollerBlockEntity.class,
                    roller -> roller.setAnimatedSpeed(-300));
        scene.world().moveSection(trainLink, util.vector().of(11f, 0, 0), 33);
        scene.world().animateBogey(new BlockPos(1, 9 ,8), -11f, 33);
        scene.special().moveParrot(birb, util.vector().of(11, 0, 0), 33);

        for (int x = 2; x < 13; x++) {
            scene.world().showSection(util.select().fromTo(x, 1, 0, x, 7, 14), Direction.WEST);
            scene.idle(3);
        }

        for (int i = 0; i < 5; i++)
            scene.world().modifyBlockEntity(new BlockPos(3, 9, 6 + i), RollerBlockEntity.class,
                    roller -> roller.setAnimatedSpeed(0));

        scene.overlay().showText(90)
                .pointAt(util.vector().topOf(7, 3, 8))
                .text("The blueprint is printed at a fixed cycle and offset, keeping roadbed supports aligned")
                .placeNearTarget();

        scene.world().hideIndependentSection(trainLink, null);
        scene.special().hideElement(birb, null);
        scene.idle(90);

        scene.world().showSection(route, Direction.DOWN);
        scene.idle(30);

        scene.overlay().showText(100)
                .attachKeyFrame()
                .pointAt(util.vector().topOf(3, 9, 6))
                .text("Curves and ramps can all be printed.")
                .placeNearTarget();
        var wholeScene = scene.world().makeSectionIndependent(util.select().fromTo(0, 1, 0, 30, 8, 15));
        var plane = scene.world().makeSectionIndependent(util.select().fromTo(0, 0, 0, 15, 1, 15));
        scene.world().moveSection(wholeScene, util.vector().of(-15, 0, 0), 100);
        scene.world().moveSection(plane, util.vector().of(-15, 0, 0), 100);

        scene.idle(100);
    }
}
