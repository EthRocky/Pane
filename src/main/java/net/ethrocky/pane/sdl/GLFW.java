package net.ethrocky.pane.sdl;

//? if >=26.3 {
/*import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLMouse;

/^* Stand-in for LWJGL's GLFW class from Minecraft 26.3, which no longer ships GLFW. The shared
 *  source still names it, so a build rule points those names here (see
 *  {@code stonecutter.gradle.kts}). Only what Pane uses is covered, and each name does the same
 *  job through SDL. The window argument is unused: SDL's cursor is global. The clipboard is not
 *  here: Pane reads and writes it through the game's keyboard handler on every version. ^/
public final class GLFW {
    /^* The Z key in the game's numbering, Pane's default overlay toggle. ^/
    public static final int GLFW_KEY_Z = InputConstants.KEY_Z;

    /^* SDL's system cursor id for the left and right resize arrow, for {@link #glfwCreateStandardCursor}. ^/
    public static final int GLFW_RESIZE_EW_CURSOR = SDLMouse.SDL_SYSTEM_CURSOR_EW_RESIZE;
    /^* SDL's system cursor id for the up and down resize arrow. ^/
    public static final int GLFW_RESIZE_NS_CURSOR = SDLMouse.SDL_SYSTEM_CURSOR_NS_RESIZE;
    /^* SDL's system cursor id for the resize arrow from top left to bottom right. ^/
    public static final int GLFW_RESIZE_NWSE_CURSOR = SDLMouse.SDL_SYSTEM_CURSOR_NWSE_RESIZE;
    /^* SDL's system cursor id for the resize arrow from top right to bottom left. ^/
    public static final int GLFW_RESIZE_NESW_CURSOR = SDLMouse.SDL_SYSTEM_CURSOR_NESW_RESIZE;

    private GLFW() {
    }

    /^* Creates the SDL system cursor for one of the shapes above.
     *  @param shape one of the GLFW_RESIZE constants in this class
     *  @return the cursor handle, or 0 on failure ^/
    public static long glfwCreateStandardCursor(int shape) {
        return SDLMouse.SDL_CreateSystemCursor(shape);
    }

    /^* Shows a cursor made by {@link #glfwCreateStandardCursor}. In GLFW 0 meant the default arrow,
     *  so 0 shows SDL's default cursor here; SDL itself would only redraw the current one.
     *  @param window unused, SDL's cursor is global
     *  @param cursor the cursor handle, or 0 for the default arrow ^/
    public static void glfwSetCursor(long window, long cursor) {
        SDLMouse.SDL_SetCursor(cursor != 0L ? cursor : SDLMouse.SDL_GetDefaultCursor());
    }
}
*///?}
