## If you maintain a submod

* We moved DA's Java classes into new packages. Temporary wrappers keep the old class names working for the submods we checked, so you have time to update without rushing out a patch on release day.
* When you next update your submod, check your Java imports and the DA script paths in your data files. For example, the Uhlan's onHitEffect moved from data.scripts.weapons.Diableavionics_uhlanEffect to diable.scripts.weapons.Diableavionics_uhlanEffect.
* To find the new path for another class, open its wrapper in compat/ and look for the name after "extends". If you change your imports, rebuild your JAR against the new Diable.jar.
