package net.kdt.pojavlaunch.fragments;

import static net.kdt.pojavlaunch.Tools.openPath;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import git.artdeell.mojo.R;

import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.instances.Instance;
import net.kdt.pojavlaunch.instances.InstanceIconProvider;
import net.kdt.pojavlaunch.instances.Instances;
import net.kdt.pojavlaunch.utils.FileUtils;

import java.io.File;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class InstanceManageFragment extends Fragment {
    public static final String TAG = "InstanceManageFragment";

    private static final int TAB_MODS = 0;
    private static final int TAB_PACKS = 1;
    private static final int TAB_WORLDS = 2;

    private static final int[] TAB_IDS = {
            R.id.k67_tab_0, R.id.k67_tab_1, R.id.k67_tab_2, R.id.k67_tab_3, R.id.k67_tab_4
    };
    private static final String[] TAB_DIRS = {"mods", "resourcepacks", "saves", "screenshots", ""};
    private static final boolean[] TAB_DELETABLE = {true, true, false, true, false};
    private static final String[] TAB_BROWSE_LABELS = {
            "تصفح المودات", "تصفح الريسورس باكات", "فتح مجلد العوالم", "فتح مجلد الصور", "فتح مجلد اللعبة"
    };
    private static final String[] TAB_EMPTY = {
            "ما فيه مودات في هذي النسخة", "ما فيه ريسورس باكات في هذي النسخة",
            "ما فيه عوالم بعد", "ما فيه صور", "المجلد فاضي"
    };

    private Instance mInstance;
    private int mTab = TAB_MODS;
    private String mFilter = "";
    private final List<File> mFiles = new ArrayList<>();
    private BaseAdapter mAdapter;
    private TextView mEmpty;
    private TextView mBrowseButton;
    private TextView[] mTabs;

    public InstanceManageFragment() {
        super(R.layout.fragment_k67_instance_manage);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mInstance = Instances.loadSelectedInstance();
        if (mInstance == null) {
            Toast.makeText(requireContext(), R.string.no_instance, Toast.LENGTH_LONG).show();
            Tools.backToMainMenu(requireActivity());
            return;
        }

        TextView title = view.findViewById(R.id.k67_manage_title);
        TextView badge = view.findViewById(R.id.k67_manage_badge);
        TextView status = view.findViewById(R.id.k67_manage_status);
        ImageView icon = view.findViewById(R.id.k67_manage_icon);
        TextView editButton = view.findViewById(R.id.k67_manage_edit);
        TextView playButton = view.findViewById(R.id.k67_manage_play);
        EditText filterEdit = view.findViewById(R.id.k67_manage_filter);
        ListView list = view.findViewById(R.id.k67_manage_list);
        mEmpty = view.findViewById(R.id.k67_manage_empty);
        mBrowseButton = view.findViewById(R.id.k67_manage_browse);

        title.setText(Tools.isValidString(mInstance.name) ? mInstance.name : mInstance.versionId);
        badge.setText(mInstance.versionId);
        status.setText((mInstance.installer != null ? "يحتاج إكمال التثبيت" : "جاهز للعب")
                + "  •  " + (mInstance.sharedData ? "بيانات مشتركة" : "بيانات خاصة بالنسخة")
                + "\nآخر لعب: " + formatLastPlayed(mInstance.lastPlayed)
                + "  •  وقت اللعب: " + formatPlayTime(mInstance.playTimeMs));
        icon.setImageDrawable(InstanceIconProvider.fetchIcon(getResources(), mInstance));

        editButton.setOnClickListener(v -> Tools.swapFragment(requireActivity(),
                InstanceEditorFragment.class, InstanceEditorFragment.TAG, null));
        playButton.setOnClickListener(v -> ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true));

        mAdapter = new BaseAdapter() {
            @Override public int getCount() { return mFiles.size(); }
            @Override public Object getItem(int position) { return mFiles.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                Context context = parent.getContext();
                View row = convertView != null ? convertView
                        : LayoutInflater.from(context).inflate(R.layout.item_k67_row, parent, false);
                File file = mFiles.get(position);
                String subtitle;
                if (mTab == TAB_WORLDS) {
                    subtitle = DateFormat.getDateInstance().format(new Date(file.lastModified()));
                } else if (file.isDirectory()) {
                    subtitle = "مجلد";
                } else {
                    subtitle = Formatter.formatShortFileSize(context, file.length());
                }
                ((TextView) row.findViewById(R.id.k67_row_title)).setText(file.getName());
                ((TextView) row.findViewById(R.id.k67_row_subtitle)).setText(subtitle);
                return row;
            }
        };
        list.setAdapter(mAdapter);
        list.setOnItemClickListener((parent, v, position, id) -> onFileClicked(mFiles.get(position)));

        filterEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                mFilter = s.toString().trim().toLowerCase(Locale.ROOT);
                reloadFiles();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        mTabs = new TextView[TAB_IDS.length];
        for (int i = 0; i < TAB_IDS.length; i++) {
            final int index = i;
            mTabs[i] = view.findViewById(TAB_IDS[i]);
            mTabs[i].setOnClickListener(v -> selectTab(index));
        }

        mBrowseButton.setOnClickListener(v -> {
            if (mTab == TAB_MODS || mTab == TAB_PACKS) {
                Bundle bundle = new Bundle(1);
                bundle.putInt(SearchModFragment.ARG_CONTENT_TYPE,
                        mTab == TAB_MODS ? SearchModFragment.MODE_MOD : SearchModFragment.MODE_RESOURCEPACK);
                Tools.swapFragment(requireActivity(), SearchModFragment.class, SearchModFragment.TAG, bundle);
                return;
            }
            File dir = currentDir();
            if (FileUtils.ensureDirectorySilently(dir)) {
                openPath(v.getContext(), dir, false);
            } else {
                Toast.makeText(v.getContext(), R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
            }
        });

        selectTab(TAB_MODS);
    }

    private void selectTab(int tab) {
        mTab = tab;
        for (int i = 0; i < mTabs.length; i++) {
            mTabs[i].setSelected(i == tab);
        }
        mBrowseButton.setText(TAB_BROWSE_LABELS[tab]);
        mEmpty.setText(TAB_EMPTY[tab]);
        reloadFiles();
    }

        private String formatLastPlayed(long time) {
        if (time <= 0) return "لم يُلعب بعد";
        if (DateUtils.isToday(time)) return "اليوم";
        if (DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS)) return "أمس";
        return DateFormat.getDateInstance().format(new Date(time));
    }

    private String formatPlayTime(long ms) {
        if (ms <= 0) return "0 د";
        long minutes = ms / 60000L;
        if (minutes < 1) return "أقل من دقيقة";
        long hours = minutes / 60;
        long rest = minutes % 60;
        return hours == 0 ? rest + " د" : hours + " س " + rest + " د";
    }

    private File currentDir() {
        File base = mInstance.getGameDirectory();
        String sub = TAB_DIRS[mTab];
        return sub.isEmpty() ? base : new File(base, sub);
    }

    private void reloadFiles() {
        mFiles.clear();
        File[] files = currentDir().listFiles();
        if (files != null) {
            Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            for (File f : files) {
                if (mFilter.isEmpty() || f.getName().toLowerCase(Locale.ROOT).contains(mFilter)) {
                    mFiles.add(f);
                }
            }
        }
        mAdapter.notifyDataSetChanged();
        mEmpty.setVisibility(mFiles.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void onFileClicked(File file) {
        if (!TAB_DELETABLE[mTab]) {
            if (file.isDirectory()) openPath(requireContext(), file, false);
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("حذف")
                .setMessage(file.getName())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) ->
                        PojavApplication.sExecutorService.execute(() -> {
                            org.apache.commons.io.FileUtils.deleteQuietly(file);
                            Tools.runOnUiThread(this::reloadFiles);
                        }))
                .show();
    }
}
