package io.github.benbiradam.forkioama.client;

/** Somebody who can draw the ground near by better than the relief does, for example with its real blocks: {@link DioramaScreen#setGroundPainter}. */
@FunctionalInterface
public interface GroundPainter {
    /**
     * Called after the relief and before the figures. {@link DioramaScreen#view()} says how one looks at it, {@link DioramaScreen#screenAt} and
     * {@link DioramaScreen#nearness} where a place is.
     *
     * @return true when the depth buffer now holds that ground, so that figures can be hidden by it
     */
    boolean paint(DioramaScreen map, Pen pen, float partial);

    /** Called after the figures and before pins and words: for smoke, fire and whatever else is in the air. The depth buffer is emptied afterwards. */
    default void over(DioramaScreen map, Pen pen, float partial) {}
}
