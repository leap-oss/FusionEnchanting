package org.leap.enchantmentfusion.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** English gameplay text uses the same effective profile as the ability handlers. */
public final class FusionDescriptions {
    private FusionDescriptions(){}
    public static String number(double value){return BigDecimal.valueOf(value).setScale(2,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();}
    private static String seconds(double base,FusionLevels.Profile p){return number(Math.max(.05,Math.round(base*20*p.power())/20d))+"s";}
    private static String effect(String name,int base,FusionLevels.Profile p){return name+" "+FusionLevels.roman(p.amplifier(base)+1);}
    public static String describe(FusionDefinition d,FusionLevels.Profile p){
        String power=number(p.power()),chance=number(p.chance()*100)+"%";
        String text=switch(d.id()){
            case "infernal_edge"->"Fully charged hits add "+seconds(3,p)+" of burning. Burning targets take +"+number(2*p.power())+" damage.";
            case "blade_storm"->"Fully charged hits inflict "+effect("Slowness",0,p)+" for "+seconds(2,p)+" on the target and up to 3 nearby monsters.";
            case "brutal_force"->"Fully charged hits deal +"+power+" damage and add a bounded knockback boost.";
            case "executioner"->"Fully charged hits deal +"+number(4*p.power())+" damage to targets at or below 25% health.";
            case "holy_flame"->"Fully charged hits deal +"+number(3*p.power())+" damage to undead and show soul flames.";
            case "soul_reaper"->"Direct melee kills on undead grant "+effect("Regeneration",0,p)+" for "+seconds(4,p)+".";
            case "scorched_venom"->"Fully charged hits inflict "+effect("Wither",0,p)+" for "+seconds(4,p)+" on arthropods.";
            case "flame_burst"->"Fully charged hits inflict "+effect("Weakness",0,p)+" for "+seconds(3,p)+" on burning targets.";
            case "hellfire"->"Fully drawn arrows deal +"+number(2*p.power())+" damage and add "+seconds(5,p)+" of burning.";
            case "impact"->"Fully drawn arrows inflict "+effect("Slowness",1,p)+" for "+seconds(2,p)+".";
            case "blast_arrow"->"Fully drawn arrows deal +"+power+" damage and inflict "+effect("Weakness",0,p)+" for "+seconds(3,p)+".";
            case "volley"->"A Multishot hit inflicts "+effect("Slowness",0,p)+" and grants "+effect("Speed",0,p)+" for "+seconds(3,p)+".";
            case "railshot"->"The first successful hit from a piercing projectile deals +"+number(3*p.power())+" damage.";
            case "prospector"->chance+" chance to turn raw iron, gold and copper from ore you mine into ingots.";
            case "excavator"->"Block drops go to your inventory and mining grants "+effect("Haste",0,p)+" for "+seconds(5,p)+".";
            case "workhorse"->chance+" chance to prevent tool wear while your food level is at least 16.";
            case "miners_luck"->chance+" chance to prevent pickaxe wear when mining ore.";
            case "preservation"->chance+" chance to prevent tool wear while sneaking.";
            case "prosperity"->"Spend up to "+FusionLevels.repairBudget(p.power())+" dropped ore XP to repair up to "+(FusionLevels.repairBudget(p.power())*3)+" durability.";
            case "retribution"->"Melee attackers receive "+effect("Weakness",0,p)+" for "+seconds(3,p)+".";
            case "molten_guard"->"Melee attackers are ignited for "+seconds(3,p)+".";
            case "reactive_armor"->"Taking explosion damage grants "+effect("Resistance",0,p)+" for "+seconds(3,p)+".";
            case "deflection"->"Taking projectile damage grants "+effect("Speed",0,p)+" for "+seconds(3,p)+".";
            case "fortified"->chance+" chance to prevent wear on this armor piece.";
            case "bloodforged"->"Direct melee monster kills repair up to "+Math.max(1,Math.round(4*p.power()))+" durability on your most damaged Bloodforged armor piece.";
            case "amphibious"->"Leaving water onto solid ground grants "+effect("Speed",0,p)+" for "+seconds(4,p)+".";
            case "glacial_step"->"Landing after falling at least 3 blocks grants "+effect("Speed",0,p)+" for "+seconds(3,p)+".";
            case "soulbound_steps"->"Damage that leaves you at 30% health or lower grants "+effect("Speed",1,p)+" for "+seconds(4,p)+".";
            case "stormcaller"->"Thrown trident hits chain "+number(2*p.power())+" damage to up to 3 monsters within 4 blocks of the target.";
            case "tempest"->"Thrown trident hits during a thunderstorm inflict "+effect("Slowness",1,p)+" for "+seconds(3,p)+".";
            case "wave_rider"->"Using Riptide grants Dolphin's Grace for "+seconds(4,p)+".";
            case "meteor"->"Mace smash attacks from at least 3 blocks deal +"+number(3*p.power())+" damage.";
            case "shockwave"->"Mace smash attacks from at least 3 blocks inflict "+effect("Weakness",0,p)+" for "+seconds(3,p)+".";
            case "comet"->"Mace smash attacks from at least 3 blocks deal +"+number(2*p.power())+" damage and add "+seconds(5,p)+" of burning.";
            case "master_angler"->chance+" chance to prevent rod wear after a successful catch.";
            case "aquanaut"->"Being underwater refreshes Night Vision for "+seconds(12,p)+".";
            case "battle_rhythm" -> "Two charged hits on the same monster within 4s add +"+number(p.rhythmDamage())+" damage on the second hit.";
            case "gravekeeper" -> "Melee undead kills grant "+number(p.extraHearts())+" absorption hearts for 6s.";
            case "deadeye" -> "Fully drawn arrows gain distance damage up to +"+number(p.deadeyeCap())+" at 30 blocks.";
            case "cover_fire" -> "Hit two monsters with one Multishot volley within 1s for "+number(p.extraHearts())+" absorption hearts for 5s.";
            case "flare_bolt" -> "The first arrow hit marks the target and up to 4 monsters within "+number(p.flareRadius())+" blocks with Glowing for 4s.";
            case "harvest" -> chance+" chance to replant a mature crop using one planting item from its drops.";
            case "trailblazer" -> "Creating a dirt path grants Speed I for "+number(p.scaled(5,0))+"s.";
            case "deep_breath" -> "At 2s of air or less underwater, restore up to "+number(p.airTicks()/20d)+"s of air.";
            case "harpoon" -> "Thrown hits within 16 blocks pull a monster up to "+number(p.harpoonPull())+" blocks toward you.";
            case "implosion" -> "Smash from 3+ blocks to pull up to 4 other monsters within "+number(p.implosionRadius())+" blocks toward impact.";
            case "rapid_reel" -> "Catch a fish and recast within 30s to shorten the next cast's wait range by "+number(p.reelReduction()*100)+"%.";
            case "campfire_catch" -> "Sneak when reeling in cod or salmon for a "+chance+" chance to cook the catch.";
            case "anglers_insight" -> chance+" chance of +1 XP when catching a fish.";
            case "endurance" -> "Chance to prevent wear increases with lost durability, up to "+chance+".";
            default->throw new IllegalArgumentException("Missing description: "+d.id());
        };
        return text+(p.cooldown()>0?" Cooldown: "+number(p.cooldown())+"s.":"");
    }
}
