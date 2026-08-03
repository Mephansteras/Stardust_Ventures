package data.scripts.campaign.customstart;

        import com.fs.starfarer.api.EveryFrameScript;
        import com.fs.starfarer.api.Global;
        import com.fs.starfarer.api.Script;
        import com.fs.starfarer.api.campaign.CampaignFleetAPI;
        import com.fs.starfarer.api.campaign.CargoAPI;
        import com.fs.starfarer.api.campaign.SectorAPI;
        import com.fs.starfarer.api.campaign.SectorEntityToken;
        import com.fs.starfarer.api.campaign.SpecialItemData;
        import com.fs.starfarer.api.campaign.InteractionDialogAPI;
        import com.fs.starfarer.api.campaign.RepLevel;
        import com.fs.starfarer.api.campaign.econ.MarketAPI;
        import com.fs.starfarer.api.util.WeightedRandomPicker;
        import exerelin.campaign.StartSetupPostTimePass;
        import com.fs.starfarer.api.campaign.rules.MemKeys;
        import com.fs.starfarer.api.campaign.rules.MemoryAPI;
        import com.fs.starfarer.api.characters.CharacterCreationData;
        import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
        import com.fs.starfarer.api.characters.PersonAPI;
        import com.fs.starfarer.api.fleet.FleetMemberAPI;
        import com.fs.starfarer.api.fleet.FleetMemberType;
        import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
        import com.fs.starfarer.api.impl.campaign.ids.*;
        import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
        import com.fs.starfarer.api.impl.campaign.rulecmd.FireBest;
        import com.fs.starfarer.api.impl.campaign.rulecmd.NGCAddStandardStartingScript;
        import com.fs.starfarer.api.util.Misc;
        import exerelin.campaign.ExerelinSetupData;
        import exerelin.campaign.PlayerFactionStore;
        import exerelin.campaign.customstart.CustomStart;
        import exerelin.utilities.StringHelper;

        import java.util.Map;

/**
 *	A Golden Ticket: Begin with a single gold Storm Seeker, credits, and bundle of blueprints
 */

public class stardust_GoldenTicketStart extends CustomStart {

    public static final String FLAGSHIP_NAME = "ISS Golden Ticket";

    @Override
    public void execute(InteractionDialogAPI dialog, Map<String, MemoryAPI> memoryMap) {
        CharacterCreationData data = (CharacterCreationData) memoryMap.get(MemKeys.LOCAL).get("$characterData");

        PlayerFactionStore.setPlayerFactionIdNGC(Factions.PLAYER);

        CampaignFleetAPI tempFleet = FleetFactoryV3.createEmptyFleet(
                PlayerFactionStore.getPlayerFactionIdNGC(), FleetTypes.PATROL_SMALL, null);

        addFleetMember("stardust_stormseeker_c_ig_stock", dialog, data, tempFleet, "flagship");

        dialog.getTextPanel().setFontSmallInsignia();

        dialog.getTextPanel().setFontInsignia();

        data.getStartingCargo().getCredits().add(30000);
        AddRemoveCommodity.addCreditsGainText(30000, dialog.getTextPanel());
        MutableCharacterStatsAPI stats = data.getPerson().getStats();
        stats.addPoints(1);

        tempFleet.getFleetData().setSyncNeeded();
        tempFleet.getFleetData().syncIfNeeded();
        tempFleet.forceSync();

        int crew = 70;
        int fuel = 80;
        int supplies = 40;
        //for (FleetMemberAPI member : tempFleet.getFleetData().getMembersListCopy()) {
        //    crew += member.getMinCrew() + (int) ((member.getMaxCrew() - member.getMinCrew()) * 0.3f);
        //    fuel += (int) member.getFuelCapacity() * 0.85f;
        //    supplies += (int) member.getBaseDeploymentCostSupplies() * 3;
        // }
        data.getStartingCargo().addItems(CargoAPI.CargoItemType.RESOURCES, Commodities.CREW, crew);
        data.getStartingCargo().addItems(CargoAPI.CargoItemType.RESOURCES, Commodities.FUEL, fuel);
        data.getStartingCargo().addItems(CargoAPI.CargoItemType.RESOURCES, Commodities.SUPPLIES, supplies);
        data.getStartingCargo().addItems(CargoAPI.CargoItemType.RESOURCES, Commodities.HEAVY_MACHINERY, 30);
        data.getStartingCargo().addSpecial(new SpecialItemData("stardust_core_package", null), 1);
        data.getStartingCargo().addSpecial(new SpecialItemData("stardust_mil_package", null), 1);

        AddRemoveCommodity.addCommodityGainText(Commodities.CREW, crew, dialog.getTextPanel());
        AddRemoveCommodity.addCommodityGainText(Commodities.FUEL, fuel, dialog.getTextPanel());
        AddRemoveCommodity.addCommodityGainText(Commodities.SUPPLIES, supplies, dialog.getTextPanel());
        AddRemoveCommodity.addCommodityGainText(Commodities.HEAVY_MACHINERY, 30, dialog.getTextPanel());

        PlayerFactionStore.setPlayerFactionIdNGC(Factions.PLAYER);
        ExerelinSetupData.getInstance().freeStart = true;

        data.addScript(new Script() {
            public void run() {
                CampaignFleetAPI fleet = Global.getSector().getPlayerFleet();

                NGCAddStandardStartingScript.adjustStartingHulls(fleet);

                fleet.getFleetData().ensureHasFlagship();

                for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
                    float max = member.getRepairTracker().getMaxCR();
                    member.getRepairTracker().setCR(max);
                }
                fleet.getFleetData().setSyncNeeded();

                Global.getSector().getPlayerFaction().setRelationship("independent", 0.25f);
                Global.getSector().getPlayerFaction().setRelationship("stardust_ventures", 0.25f);

                // Stardust Ventures is giving the ship away, so start the player where SDV has a
                // presence. Nex's free-start placement has already run by the first campaign frame;
                // this one-shot script relocates on top of it (or leaves it, if there's no SDV spot).
                Global.getSector().addScript(new stardust_GoldenTicketSpawnScript());
            }
        });

        dialog.getVisualPanel().showFleetInfo(StringHelper.getString("exerelin_ngc", "playerFleet", true),
                tempFleet, null, null);

        // Custom starts skip Nex's background-selection step by default (Nex's own Spacer start also
        // goes straight to nex_NGCDone). Route through it here - the same way DerelictFleet/TemplarApostate
        // fire a later step from Java - so the Prospector (and any other) background can be chosen with
        // the Golden Ticket. The background dialog supplies its own Done (-> nex_NGCDone) and Go Back.
        FireBest.fire(null, dialog, memoryMap, "NewGameBackgroundSelection");
    }

    public void addFleetMember(String vid, InteractionDialogAPI dialog, CharacterCreationData data, CampaignFleetAPI fleet, String special) {
        data.addStartingFleetMember(vid, FleetMemberType.SHIP);
        FleetMemberAPI temp = Global.getFactory().createFleetMember(FleetMemberType.SHIP, vid);
        fleet.getFleetData().addFleetMember(temp);
        temp.getRepairTracker().setCR(0.7f);

        if (special.equals("flagship")) {
            fleet.getFleetData().setFlagship(temp);
            temp.setCaptain(data.getPerson());
            temp.setShipName(FLAGSHIP_NAME);
        }
    }

    /**
     * Relocates the player to a Stardust Ventures presence on the first campaign frame, overriding
     * Nex's free-start placement. Runs exactly once. A valid spot is an SDV-owned world OR a world
     * hosting the SDV shop ("stardust_market"), in a normal core system - systems tagged
     * do_not_respawn_player_in or theme_hidden (e.g. Wayfarer's Rest, Mystic Grilltopia) are skipped,
     * matching how Nex itself picks spawns. If there is no valid SDV spot (SDV colonies/shops turned
     * off), it does nothing and the player keeps Nex's random-core placement.
     */
    public static class stardust_GoldenTicketSpawnScript implements EveryFrameScript {

        public static final String SDV_FACTION = "stardust_ventures";
        public static final String SDV_SHOP_SUBMARKET = "stardust_market";

        private boolean done = false;

        public boolean isDone() {
            return done;
        }

        public boolean runWhilePaused() {
            return true;
        }

        public void advance(float amount) {
            if (done) return;
            SectorAPI sector = Global.getSector();
            if (sector == null || sector.getEconomy() == null) return;
            CampaignFleetAPI playerFleet = sector.getPlayerFleet();
            if (playerFleet == null || playerFleet.getContainingLocation() == null) return;

            done = true; // one-shot regardless of outcome

            // Name the flagship here, on the first campaign frame, rather than during NGC setup.
            // The starting ship is built from just a variant id and the game assigns it a random
            // name during setup (AFTER the NGC scripts run), so naming it any earlier is overwritten.
            FleetMemberAPI flagship = playerFleet.getFlagship();
            if (flagship != null) {
                flagship.setShipName(FLAGSHIP_NAME);
            }

            SectorEntityToken dest = pickStardustSpawn();
            if (dest != null) {
                StartSetupPostTimePass.sendPlayerFleetToLocation(playerFleet, dest);
            }
        }

        private SectorEntityToken pickStardustSpawn() {
            WeightedRandomPicker<SectorEntityToken> picker = new WeightedRandomPicker<SectorEntityToken>();
            for (MarketAPI market : Global.getSector().getEconomy().getMarketsCopy()) {
                if (market.getPrimaryEntity() == null) continue;
                if (market.getContainingLocation() == null) continue;
                if (market.isHidden()) continue;
                if (market.getContainingLocation().hasTag("do_not_respawn_player_in")) continue;
                if (market.getContainingLocation().hasTag(Tags.THEME_HIDDEN)) continue;
                if (market.getFaction().isAtBest(Factions.PLAYER, RepLevel.INHOSPITABLE)) continue;

                boolean sdvOwned = SDV_FACTION.equals(market.getFactionId());
                boolean sdvShop = market.hasSubmarket(SDV_SHOP_SUBMARKET);
                if (!sdvOwned && !sdvShop) continue;

                picker.add(market.getPrimaryEntity(), Math.max(1f, market.getSize()));
            }
            return picker.pick();
        }
    }
}
