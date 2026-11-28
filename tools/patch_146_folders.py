import io
import sys

ROOT = "app/src/main/java/com/bouncerz/ui/"
MAIN = ROOT + "MainActivity.java"
REPO = ROOT + "AppRepo.java"


def edit(path, pairs):
    with io.open(path, encoding="utf-8") as f:
        text = f.read()
    for old, new, count in pairs:
        found = text.count(old)
        if found != count:
            sys.exit("anchor count %d (wanted %d) in %s:\n%s" % (found, count, path, old[:300]))
        text = text.replace(old, new)
    with io.open(path, "w", encoding="utf-8") as f:
        f.write(text)
    print("patched " + path)


# --------------------------------------------------------------- AppRepo
edit(REPO, [(
    """    public void renameFolder(Folder folder, String name) {""",
    """    /** Moves an app to another place inside a folder; the rest close up around it. */
    public boolean moveInFolder(Folder folder, int from, int to) {
        if (folder == null || from < 0 || from >= folder.apps.size()) {
            return false;
        }
        int target = Math.max(0, Math.min(to, folder.apps.size() - 1));
        if (target == from) {
            return false;
        }
        AppEntry entry = folder.apps.remove(from);
        folder.apps.add(target, entry);
        return true;
    }

    public void renameFolder(Folder folder, String name) {""",
    1,
)])

# ----------------------------------------------------------- MainActivity
pairs = []

# import for the dismiss listener
pairs.append((
    "import android.content.Context;\nimport android.content.Intent;",
    "import android.content.Context;\nimport android.content.DialogInterface;\nimport android.content.Intent;",
    1,
))

# folder apps get their own menu context
pairs.append((
    "    private static final int WHERE_DRAWER = 2;",
    "    private static final int WHERE_DRAWER = 2;\n    private static final int WHERE_FOLDER = 3;",
    1,
))

# state for the folder card and the reorder drag inside it
pairs.append((
    "    private boolean hexSyncing;",
    """    private boolean hexSyncing;
    /** One folder card is open at most; this rebuilds its grid without closing it. */
    private Runnable folderRefresh;
    private AppRepo.Folder folderDragFolder;
    private AppEntry folderDragEntry;
    private int folderDragFrom = -1;
    private int folderDragTarget = -1;
    private boolean folderDragMoved;
    private boolean folderDragEnded;
    private View folderDragSource;""",
    1,
))

# overload so a menu can know which folder it was opened from
pairs.append((
    """    private void showAppMenu(final AppEntry entry, final int where, final int slotIndex) {
        final Dialog dialog = new Dialog(this);""",
    """    private void showAppMenu(final AppEntry entry, final int where, final int slotIndex) {
        showAppMenu(entry, where, slotIndex, null);
    }

    private void showAppMenu(final AppEntry entry, final int where, final int slotIndex,
                             final AppRepo.Folder folder) {
        final Dialog dialog = new Dialog(this);""",
    1,
))

# a folder app is taken out of its folder rather than off the home screen
pairs.append((
    """        } else {
            addSheetRow(box, getString(R.string.action_add_home), false, new View.OnClickListener() {""",
    """        } else if (where == WHERE_FOLDER) {
            addSheetRow(box, getString(R.string.action_remove_from_folder), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            if (folder == null) {
                                return;
                            }
                            repo.removeFromFolder(folder, entry);
                            repo.saveLayout(prefs);
                            rebuildHome();
                            if (folderRefresh != null) {
                                folderRefresh.run();
                            }
                        }
                    });
        } else {
            addSheetRow(box, getString(R.string.action_add_home), false, new View.OnClickListener() {""",
    1,
))

# the folder card can rebuild itself in place
pairs.append((
    """        final LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        fillFolderGrid(grid, folder, dialog, count);""",
    """        final LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        fillFolderGrid(grid, folder, dialog, count);

        // Renaming, moving or pulling an app out keeps the card open and simply
        // redraws the grid, so the folder never blinks shut and back open.
        folderRefresh = new Runnable() {
            @Override
            public void run() {
                if (repo.folderById(folder.id) == null) {
                    dialog.dismiss();
                    return;
                }
                fillFolderGrid(grid, folder, dialog, count);
                staggerFolderGrid(grid);
            }
        };
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dismissed) {
                folderRefresh = null;
                cancelFolderDrag();
            }
        });""",
    1,
))

# tell people the new gesture exists
pairs.append((
    """        box.addView(scroller, scrollerParams);""",
    """        box.addView(scroller, scrollerParams);

        TextView hint = new TextView(this);
        hint.setText(R.string.folder_hint);
        hint.setTextSize(11f);
        hint.setTextColor(pal.textFaint);
        hint.setLineSpacing(Ui.dp(this, 1), 1f);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = Ui.dp(this, 12);
        box.addView(hint, hintParams);
        Fx.rise(hint, 200L, 6);""",
    1,
))

# cells need to know where they sit so a drop can move them
pairs.append((
    """                    row.addView(buildFolderCell(folder, folder.apps.get(index), dialog, grid, count),
                            cellParams);""",
    """                    row.addView(buildFolderCell(folder, index, folder.apps.get(index),
                            dialog, grid, count), cellParams);""",
    1,
))

pairs.append((
    """    private View buildFolderCell(final AppRepo.Folder folder, final AppEntry entry,
                                 final Dialog dialog, final LinearLayout grid,
                                 final TextView count) {""",
    """    private View buildFolderCell(final AppRepo.Folder folder, final int index,
                                 final AppEntry entry, final Dialog dialog,
                                 final LinearLayout grid, final TextView count) {""",
    1,
))

# tap zooms through the tile; a hold picks it up
pairs.append((
    """        cell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Fx.pop(v);
                // Let the tap land before the app takes the screen.
                v.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        launch(entry);
                    }
                }, 150L);
            }
        });
        cell.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(final View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                // The tile shrinks away and the rest of the grid settles into the gap.
                v.animate().cancel();
                v.animate().scaleX(0.7f).scaleY(0.7f).alpha(0f).setDuration(Fx.FAST)
                        .setInterpolator(Fx.ease()).withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                repo.removeFromFolder(folder, entry);
                                repo.saveLayout(prefs);
                                rebuildHome();
                                fillFolderGrid(grid, folder, dialog, count);
                            }
                        }).start();
                return true;
            }
        });
        return cell;""",
    """        cell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (folderDragEntry != null) {
                    return;
                }
                // The tile swells towards the screen before the app takes over, so a
                // tap reads as the app growing out of the folder instead of a cut.
                v.animate().cancel();
                v.animate().scaleX(1.12f).scaleY(1.12f).alpha(0.8f).setDuration(120L)
                        .setInterpolator(Fx.ease()).start();
                v.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        launch(entry);
                    }
                }, 140L);
            }
        });
        cell.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                beginFolderDrag(v, folder, index);
                return true;
            }
        });
        // Hovering a dragged app over another tile marks the place it would land in.
        cell.setOnDragListener(new View.OnDragListener() {
            @Override
            public boolean onDrag(View view, DragEvent event) {
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED:
                        return folderDragEntry != null;
                    case DragEvent.ACTION_DRAG_ENTERED:
                        folderDragTarget = index;
                        if (index != folderDragFrom) {
                            folderDragMoved = true;
                        }
                        markFolderCell(view, true);
                        return true;
                    case DragEvent.ACTION_DRAG_EXITED:
                        markFolderCell(view, false);
                        return true;
                    case DragEvent.ACTION_DRAG_ENDED:
                        markFolderCell(view, false);
                        finishFolderDrag();
                        return true;
                    default:
                        return false;
                }
            }
        });
        return cell;""",
    1,
))

# the reorder machinery lives next to the folder card
pairs.append((
    """    /** The tiles come up in a short wave once the card is on screen. */""",
    """    /** Lifts one app of a folder so it can be dropped in another place inside it. */
    private void beginFolderDrag(View view, AppRepo.Folder folder, int index) {
        if (folderDragEntry != null || index < 0 || index >= folder.apps.size()) {
            return;
        }
        folderDragFolder = folder;
        folderDragEntry = folder.apps.get(index);
        folderDragFrom = index;
        folderDragTarget = index;
        folderDragMoved = false;
        folderDragEnded = false;
        folderDragSource = view;
        Fx.lift(view);
        try {
            ClipData data = ClipData.newPlainText("Zenith OS", folderDragEntry.label);
            View.DragShadowBuilder shadow = new View.DragShadowBuilder(view);
            view.startDragAndDrop(data, shadow, null, 0);
        } catch (Throwable t) {
            cancelFolderDrag();
        }
    }

    private void cancelFolderDrag() {
        View source = folderDragSource;
        folderDragSource = null;
        folderDragFolder = null;
        folderDragEntry = null;
        folderDragFrom = -1;
        folderDragTarget = -1;
        folderDragMoved = false;
        if (source != null) {
            Fx.drop(source);
        }
    }

    /**
     * A released folder drag either moves the app to where it was dropped, or - when the
     * tile was only held and let go - opens that app's options.
     */
    private void finishFolderDrag() {
        if (folderDragEnded) {
            return;
        }
        folderDragEnded = true;
        AppRepo.Folder folder = folderDragFolder;
        AppEntry entry = folderDragEntry;
        int from = folderDragFrom;
        int to = folderDragTarget;
        boolean moved = folderDragMoved;
        cancelFolderDrag();
        if (folder == null || entry == null) {
            return;
        }
        if (moved) {
            if (repo.moveInFolder(folder, from, to)) {
                repo.saveLayout(prefs);
                rebuildHome();
                Fx.reform(favoritesGrid);
                if (folderRefresh != null) {
                    folderRefresh.run();
                }
            }
            return;
        }
        showAppMenu(entry, WHERE_FOLDER, from, folder);
    }

    /** The tile under a dragged app leans towards it and wears the accent colour. */
    private void markFolderCell(View cell, boolean active) {
        Fx.mark(cell, active);
        cell.setBackground(active
                ? Ui.roundStroke(Theme.alpha(pal.accent, 42), Ui.dp(this, 18),
                        Ui.dp(this, 2), pal.accent)
                : Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 18), pal.ripple));
    }

    /** The tiles come up in a short wave once the card is on screen. */""",
    1,
))

# menus unfold row by row rather than all at once
pairs.append((
    """        window.setLayout(width, height);
        dialog.show();
    }""",
    """        window.setLayout(width, height);
        dialog.show();
        if (windowAnimation != R.style.FolderAnimation) {
            staggerSheet(content);
        }
    }

    /** Sheet rows arrive in a short wave, so a menu unfolds instead of popping in. */
    private void staggerSheet(View content) {
        ViewGroup group = null;
        if (content instanceof ScrollView) {
            View first = ((ScrollView) content).getChildAt(0);
            if (first instanceof ViewGroup) {
                group = (ViewGroup) first;
            }
        } else if (content instanceof ViewGroup) {
            group = (ViewGroup) content;
        }
        if (group == null) {
            return;
        }
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) {
                continue;
            }
            Fx.rise(child, 30L + Math.min(i, 11) * 18L, 6);
        }
    }""",
    1,
))

# picking a home tile up and putting it down is eased, not a hard alpha change
pairs.append(("        view.setAlpha(0.35f);\n        try {", "        Fx.lift(view);\n        try {", 2))
pairs.append(("            view.setAlpha(1f);\n            dragSourceView = null;",
              "            Fx.drop(view);\n            dragSourceView = null;", 2))
pairs.append(("            dragSourceView.setAlpha(1f);\n            dragSourceView = null;",
              "            Fx.drop(dragSourceView);\n            dragSourceView = null;", 1))

# the home grid eases into its new arrangement after a move
pairs.append((
    """        repo.saveLayout(prefs);
        rebuildHome();
        rebuildDock();""",
    """        repo.saveLayout(prefs);
        rebuildHome();
        rebuildDock();
        Fx.reform(favoritesGrid);""",
    2,
))

edit(MAIN, pairs)
print("done")
