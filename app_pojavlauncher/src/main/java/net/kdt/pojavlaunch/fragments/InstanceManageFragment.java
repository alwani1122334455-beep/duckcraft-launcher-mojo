package net.kdt.pojavlaunch.fragments;

import static net.kdt.pojavlaunch.Tools.openPath;

import android.content.Context;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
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
import net.kdt.pojavlaunch.instances.Instance;
import net.kdt.pojavlaunch.instances.Instances;
import net.kdt.pojavlaunch.utils.FileUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class InstanceManageFragment extends Fragment {
    public static final String TAG = "InstanceManageFragment";

    private static final int TAB_MODS = 0;
    private static final int TAB_PACKS = 1;
    private static final int TAB_FILES = 2;

    private Instance mInstance;
    private int mTab = TAB_MODS;
    private final List<File> mFiles = new ArrayList<>();
    private BaseAdapter mAdapter;
    private TextView mEmpty;
    private TextView mActionButton;
    private TextView mTabMods;
    private TextView mTabPacks;
    private TextView mTabFiles;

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
        TextView subtitle = view.findViewById(R.id.k67_manage_subtitle);
        TextView editButton = view.findViewById(R.id.k67_manage_edit);
        mTabMods = view.findViewById(R.id.k67_tab_mods);
        mTabPacks = view.findViewById(R.id.k67_tab_packs);
        mTabFiles = view.findViewById(R.id.k67_tab_files);
        ListView list = view.findViewById(R.id.k67_manage_list);
        mEmpty = view.findViewById(R.id.k67_manage_empty);
        mActionButton = view.findViewById(R.id.k67_manage_action);

        title.setText(Tools.isValidString(mInstance.name) ? mInstance.name : mInstance.versionId);
        subtitle.setText(mInstance.versionId);

        editButton.setOnClickListener(v -> Tools.swapFragment(requireActivity(),
                InstanceEditorFragment.class, InstanceEditorFragment.TAG, null));

        mAdapter = new BaseAdapter() {
            @Override public int getCount() { return mFiles.size(); }
            @Override public Object getItem(int position) { return mFiles.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                Context context = parent.getContext();
                View row = convertView != null ? convertView
                        : LayoutInflater.from(context).inflate(R.layout.item_k67_row, parent, false);
                File file = mFiles.get(position);
                ((TextView) row.findViewById(R.id.k67_row_title)).setText(file.getName());
                ((TextView) row.findViewById(R.id.k67_row_subtitle)).setText(
                        file.isDirectory() ? "مجلد" : Formatter.formatShortFileSize(context, file.length()));
                return row;
            }
        };
        list.setAdapter(mAdapter);
        list.setOnItemClickListener((parent, v, position, id) -> onFileClicked(mFiles.get(position)));

        mTabMods.setOnClickListener(v -> selectTab(TAB_MODS));
        mTabPacks.setOnClickListener(v -> selectTab(TAB_PACKS));
        mTabFiles.setOnClickListener(v -> selectTab(TAB_FILES));

        mActionButton.setOnClickListener(v -> {
            if (mTab == TAB_FILES) {
                File dir = mInstance.getGameDirectory();
                if (FileUtils.ensureDirectorySilently(dir)) {
                    openPath(v.getContext(), dir, false);
                } else {
                    Toast.makeText(v.getContext(), R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
                }
                return;
            }
            Bundle bundle = new Bundle(1);
            bundle.putInt(SearchModFragment.ARG_CONTENT_TYPE,
                    mTab == TAB_MODS ? SearchModFragment.MODE_MOD : SearchModFragment.MODE_RESOURCEPACK);
            Tools.swapFragment(requireActivity(), SearchModFragment.class, SearchModFragment.TAG, bundle);
        });

        selectTab(TAB_MODS);
    }

    private void selectTab(int tab) {
        mTab = tab;
        mTabMods.setSelected(tab == TAB_MODS);
        mTabPacks.setSelected(tab == TAB_PACKS);
        mTabFiles.setSelected(tab == TAB_FILES);
        if (tab == TAB_MODS) {
            mActionButton.setText("تصفح وتنزيل مودات");
            mEmpty.setText("ما فيه مودات في هذي النسخة");
        } else if (tab == TAB_PACKS) {
            mActionButton.setText("تصفح وتنزيل ريسورس باكات");
            mEmpty.setText("ما فيه ريسورس باكات في هذي النسخة");
        } else {
            mActionButton.setText("فتح مجلد اللعبة");
            mEmpty.setText("المجلد فاضي");
        }
        reloadFiles();
    }

    private File currentDir() {
        File base = mInstance.getGameDirectory();
        if (mTab == TAB_MODS) return new File(base, "mods");
        if (mTab == TAB_PACKS) return new File(base, "resourcepacks");
        return base;
    }

    private void reloadFiles() {
        mFiles.clear();
        File[] files = currentDir().listFiles();
        if (files != null) {
            Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            mFiles.addAll(Arrays.asList(files));
        }
        mAdapter.notifyDataSetChanged();
        mEmpty.setVisibility(mFiles.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void onFileClicked(File file) {
        if (mTab == TAB_FILES) {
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
