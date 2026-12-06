package net.ethrocky.pane.markup;

import net.ethrocky.pane.widget.Window;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/** File-driven windows: build a window from a .pml (+ optional .pss) and rebuild
 *  it whenever either file changes. Callbacks fire on a daemon watcher thread, so
 *  the caller marshals to its render thread. A failed rebuild reports the error
 *  and keeps the previous window alive. */
public final class PaneMarkup {
    private PaneMarkup() {
    }

    /** One synchronous build (errors propagate), then watch until closed. The first
     *  {@code onReload} runs on the calling thread; later ones run on the watcher thread,
     *  each with a brand new window, so the caller swaps the old one out itself.
     *  @param pml the markup file
     *  @param pss the stylesheet, or null for none; a missing file is skipped on each build
     *  @param ctx supplies the states and actions the markup names, shared by every rebuild
     *  @param onReload receives each newly built window
     *  @param onError receives the error from a failed rebuild, on the watcher thread
     *  @return closing it stops the watcher thread
     *  @throws IOException if the file system cannot watch the files' folders
     *  @throws PmlException if the first build fails; a bad stylesheet throws
     *          {@link PssException} instead */
    public static AutoCloseable watch(Path pml, Path pss, PmlContext ctx,
                                      Consumer<Window> onReload, Consumer<Exception> onError) throws IOException {
        onReload.accept(build(pml, pss, ctx));

        WatchService watcher = FileSystems.getDefault().newWatchService();
        Set<Path> dirs = new HashSet<>();
        dirs.add(pml.toAbsolutePath().getParent());
        if (pss != null) dirs.add(pss.toAbsolutePath().getParent());
        try {
            for (Path dir : dirs) {
                dir.register(watcher, StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_CREATE);
            }
        } catch (IOException | RuntimeException e) {
            // A folder that cannot be watched (one that does not exist, say) must not leak the service.
            try {
                watcher.close();
            } catch (IOException closeError) {
                e.addSuppressed(closeError);
            }
            throw e;
        }

        Set<Path> watched = new HashSet<>();
        watched.add(pml.getFileName());
        if (pss != null) watched.add(pss.getFileName());

        Thread thread = new Thread(() -> {
            try {
                while (true) {
                    WatchKey key = watcher.take();
                    boolean relevant = false;
                    for (WatchEvent<?> event : key.pollEvents()) {
                        if (event.context() instanceof Path p && watched.contains(p.getFileName())) {
                            relevant = true;
                        }
                    }
                    key.reset();
                    if (!relevant) continue;
                    // Editors fire several events per save, so settle before rebuilding.
                    Thread.sleep(150);
                    while (watcher.poll() instanceof WatchKey extra) {
                        extra.pollEvents();
                        extra.reset();
                    }
                    try {
                        onReload.accept(build(pml, pss, ctx));
                    } catch (Exception e) {
                        onError.accept(e);
                    }
                }
            } catch (InterruptedException | java.nio.file.ClosedWatchServiceException ignored) {
                // closed: fall through
            }
        }, "pane-markup-watch");
        thread.setDaemon(true);
        thread.start();

        return () -> {
            thread.interrupt();
            watcher.close();
        };
    }

    /** One-shot build from files, read as UTF-8. The stylesheet, when there is one, is applied
     *  to the new window before it is returned.
     *  @param pml the markup file
     *  @param pss the stylesheet, or null; a path to a missing file is skipped
     *  @param ctx supplies the states and actions the markup names
     *  @return the new window, not yet shown
     *  @throws PmlException if a file cannot be read or the markup is invalid
     *  @throws PssException if the stylesheet is invalid */
    public static Window build(Path pml, Path pss, PmlContext ctx) {
        try {
            Window win = Pml.window(Files.readString(pml), ctx);
            if (pss != null && Files.exists(pss)) {
                Pss.apply(win, Pss.parse(Files.readString(pss)));
            }
            return win;
        } catch (IOException e) {
            throw new PmlException("Cannot read markup file: " + e.getMessage(), e);
        }
    }
}
