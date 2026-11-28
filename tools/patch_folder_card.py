"""Rebuilds the folder card: preview header, app-count line, tile grid, in-place removal."""
import io

PATH = 'app/src/main/java/com/bouncerz/ui/MainActivity.java'
src = io.open(PATH, encoding='utf-8').read()

START = '    private void showFolder(final AppRepo.Folder folder) {'
END = '    private void showFolderMenu(final AppRepo.Folder folder) {'
lines = src.split('\n')
starts = [i for i, l in enumerate(lines) if l == START]
ends = [i for i, l in enumerate(lines) if l == END]
assert len(starts) == 1 and len(ends) == 1, (starts, ends)
s, e = starts[0], ends[0]
assert e > s
old_block = '\n'.join(lines[s:e])
assert 'folder_empty' in old_block and 'action_remove_folder' in old_block, 'unexpected block'

NEW = r'''    private static final int FOLDER_COLUMNS = 4;

    /**
     * A folder opens as a card: a small preview of what is inside, how many apps it holds, and
     * the apps themselves laid out like a miniature home screen instead of a plain list.
     */
    private void showFolder(final AppRepo.Folder folder) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();

        View grabber = new View(this);
        grabber.setBackground(Ui.round(pal.stroke, Ui.dp(this, 2)));
        LinearLayout.LayoutParams grabberParams = new LinearLayout.LayoutParams(
                Ui.dp(this, 36), Ui.dp(this, 4));
        grabberParams.gravity = Gravity.CENTER_HORIZONTAL;
        grabberParams.bottomMargin = Ui.dp(this, 16);
        box.addView(grabber, grabberParams);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        // The accent-tinted chip is the same 2x2 thumbnail the folder wears on the home screen.
        LinearLayout preview = new LinearLayout(this);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        preview.setBackground(Ui.round(Theme.alpha(pal.accent, 46), Ui.dp(this, 15)));
        for (int rowIndex = 0; rowIndex < 2; rowIndex++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int column = 0; column < 2; column++) {
                int position = rowIndex * 2 + column;
                ImageView icon = new ImageView(this);
                if (position < folder.apps.size()) {
                    icon.setImageDrawable(folder.apps.get(position).icon);
                }
                row.addView(icon, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            }
            preview.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        header.addView(preview, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText(folder.name);
        title.setTextSize(18f);
        title.setTextColor(pal.text);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        names.addView(title);

        final TextView count = new TextView(this);
        count.setText(folderCount(folder.apps.size()));
        count.setTextSize(12f);
        count.setTextColor(pal.textFaint);
        LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countParams.topMargin = Ui.dp(this, 2);
        names.addView(count, countParams);

        LinearLayout.LayoutParams namesParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        namesParams.leftMargin = Ui.dp(this, 12);
        header.addView(names, namesParams);
        box.addView(header);

        final LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        fillFolderGrid(grid, folder, dialog, count);

        ScrollView scroller = new ScrollView(this);
        scroller.setClipToPadding(false);
        scroller.addView(grid, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollerParams.topMargin = Ui.dp(this, 14);
        // Four rows fit comfortably; a bigger folder scrolls inside the card instead of
        // running off the bottom of the screen.
        int rows = (folder.apps.size() + FOLDER_COLUMNS - 1) / FOLDER_COLUMNS;
        if (rows > 4) {
            scrollerParams.height = Ui.dp(this, 90) * 4;
        }
        box.addView(scroller, scrollerParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        TextView rename = dialogButton(getString(R.string.action_rename_folder), false);
        rename.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showRenameFolderDialog(folder);
            }
        });
        actions.addView(rename, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView remove = dialogButton(getString(R.string.action_remove_folder), true);
        remove.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                repo.deleteFolder(folder);
                repo.saveLayout(prefs);
                rebuildHome();
                Toast.makeText(MainActivity.this, R.string.folder_removed, Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        removeParams.leftMargin = Ui.dp(this, 8);
        actions.addView(remove, removeParams);

        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = Ui.dp(this, 18);
        box.addView(actions, actionsParams);

        showSheet(dialog, box, false, R.style.FolderAnimation);
        staggerFolderGrid(grid);
    }

    private String folderCount(int count) {
        return count == 1 ? getString(R.string.folder_app_one)
                : getString(R.string.folder_app_many, count);
    }

    /**
     * Lays the folder's apps out four to a row. It also runs after an app is pulled out, so the
     * card stays open and simply closes the gap instead of dismissing and reopening itself.
     */
    private void fillFolderGrid(final LinearLayout grid, final AppRepo.Folder folder,
                                final Dialog dialog, final TextView count) {
        grid.removeAllViews();
        count.setText(folderCount(folder.apps.size()));
        if (folder.apps.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.folder_empty);
            empty.setTextSize(14f);
            empty.setTextColor(pal.textDim);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 16));
            grid.addView(empty);
            return;
        }
        for (int start = 0; start < folder.apps.size(); start += FOLDER_COLUMNS) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int column = 0; column < FOLDER_COLUMNS; column++) {
                int index = start + column;
                LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (column > 0) {
                    cellParams.leftMargin = Ui.dp(this, 4);
                }
                if (index < folder.apps.size()) {
                    row.addView(buildFolderCell(folder, folder.apps.get(index), dialog, grid, count),
                            cellParams);
                } else {
                    // Spacers keep a short last row aligned with the rows above it.
                    row.addView(new View(this), cellParams);
                }
            }
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = Ui.dp(this, 6);
            grid.addView(row, rowParams);
        }
    }

    private View buildFolderCell(final AppRepo.Folder folder, final AppEntry entry,
                                 final Dialog dialog, final LinearLayout grid,
                                 final TextView count) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setClickable(true);
        cell.setFocusable(true);
        cell.setPadding(Ui.dp(this, 3), Ui.dp(this, 6), Ui.dp(this, 3), Ui.dp(this, 6));
        cell.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 18), pal.ripple));
        cell.setContentDescription(entry.label);

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(entry.icon);
        icon.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        icon.setBackground(Ui.round(pal.tileBg, Ui.tileRadius(this, prefs.tileShape(), 52)));
        cell.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));

        TextView label = new TextView(this);
        label.setText(entry.label);
        label.setTextSize(10.5f);
        label.setTextColor(pal.textDim);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = Ui.dp(this, 5);
        cell.addView(label, labelParams);

        cell.setOnClickListener(new View.OnClickListener() {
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
        return cell;
    }

    /** The tiles come up in a short wave once the card is on screen. */
    private void staggerFolderGrid(final LinearLayout grid) {
        int index = 0;
        for (int i = 0; i < grid.getChildCount(); i++) {
            View row = grid.getChildAt(i);
            if (!(row instanceof LinearLayout)) {
                continue;
            }
            LinearLayout cells = (LinearLayout) row;
            for (int c = 0; c < cells.getChildCount(); c++) {
                View cell = cells.getChildAt(c);
                if (cell.getContentDescription() != null) {
                    Fx.rise(cell, 70L + Math.min(index, 12) * 20L, 8);
                    index++;
                }
            }
        }
    }

'''

lines[s:e] = NEW.split('\n')
src = '\n'.join(lines)

# showSheet gains a window-animation parameter so the folder card can zoom in.
old_show = '''    private void showSheet(final Dialog dialog, View content, boolean tall) {
        dialog.setContentView(content);'''
new_show = '''    private void showSheet(final Dialog dialog, View content, boolean tall) {
        showSheet(dialog, content, tall, R.style.SheetAnimation);
    }

    private void showSheet(final Dialog dialog, View content, boolean tall, int windowAnimation) {
        dialog.setContentView(content);'''
assert src.count(old_show) == 1, 'showSheet anchor'
src = src.replace(old_show, new_show)
old_anim = '        window.setWindowAnimations(R.style.SheetAnimation);'
assert src.count(old_anim) == 1, 'window animations anchor'
src = src.replace(old_anim, '        window.setWindowAnimations(windowAnimation);')

# The home tile shows how many apps hide behind the four previewed icons.
old_tile = '        tile.addView(grid, new LinearLayout.LayoutParams(sizePx, sizePx));'
new_tile = '''        // A folder holding more than the four previewed icons says how many are left over.
        FrameLayout preview = new FrameLayout(this);
        preview.addView(grid, new FrameLayout.LayoutParams(sizePx, sizePx));
        if (folder.apps.size() > 4) {
            TextView more = new TextView(this);
            more.setText("+" + (folder.apps.size() - 4));
            more.setTextSize(9.5f);
            more.setTextColor(pal.onAccent);
            more.setGravity(Gravity.CENTER);
            more.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            more.setPadding(Ui.dp(this, 5), Ui.dp(this, 1), Ui.dp(this, 5), Ui.dp(this, 2));
            more.setBackground(Ui.round(pal.accent, Ui.dp(this, 8)));
            FrameLayout.LayoutParams moreParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            moreParams.gravity = Gravity.BOTTOM | Gravity.END;
            preview.addView(more, moreParams);
        }
        tile.addView(preview, new LinearLayout.LayoutParams(sizePx, sizePx));'''
assert src.count(old_tile) == 1, 'folder tile anchor'
src = src.replace(old_tile, new_tile)

io.open(PATH, 'w', encoding='utf-8').write(src)
print('patched, lines now', src.count('\n') + 1)
