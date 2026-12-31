package net.minecraftforge.fml.common;

/** Only to compile against, not in the jar. */
@java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
@java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE)
public @interface Mod {
    String value();
}
