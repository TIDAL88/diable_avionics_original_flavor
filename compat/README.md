# Submod compatibility

We moved Diable Avionics' Java classes into new packages. That left some submods pointing to the old class names. Even one missing weapon effect can stop Starsector from starting.

The wrappers in `compat/` keep those names working for now. It's a temporary fix so you have time to update your submod without having to rush out a patch the day we release.

## If you maintain a submod

When you next update your mod, check your Java imports and any DA scripts you reference in your data files. For example, if your projectile uses the Uhlan effect, change its `onHitEffect` from `data.scripts.weapons.Diableavionics_uhlanEffect` to `diable.scripts.weapons.Diableavionics_uhlanEffect`.

For other classes, open the matching wrapper in `compat/`. The name after `extends` is the one to use. If you changed your Java imports, rebuild your JAR against the updated `Diable.jar`.