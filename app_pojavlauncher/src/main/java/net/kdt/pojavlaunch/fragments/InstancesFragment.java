package net.kdt.pojavlaunch.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import git.artdeell.mojo.R;

import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.instances.DisplayInstance;
import net.kdt.pojavlaunch.instances.Instances;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class InstancesFragment extends Fragment {
    public static final String TAG = "InstancesFragment";

    private final List<DisplayInstance> mItems = new ArrayList<>();
    private BaseAdapter mAdapter;

    public InstancesFragment() {
        super(R.layout.fragment_k67_instances);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        ListView list = view.findViewById(R.id.k67_instances_list);
        TextView createButton = view.findViewById(R.id.k67_instances_create);

        mAdapter = new BaseAdapter() {
            @Override public int getCount() { return mItems.size(); }
            @Override public Object getItem(int position) { return mItems.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                View row = convertView != null ? convertView
                        : LayoutInflater.from(parent.getContext()).inflate(R.layout.item_k67_row, parent, false);
                DisplayInstance instance = mItems.get(position);
                String title = Tools.isValidString(instance.name) ? instance.name : instance.versionId;
                ((TextView) row.findViewById(R.id.k67_row_title)).setText(title);
                ((TextView) row.findViewById(R.id.k67_row_subtitle)).setText(instance.versionId);
                return row;
            }
        };
        list.setAdapter(mAdapter);

        list.setOnItemClickListener((parent, v, position, id) -> {
            Instances.setSelectedInstance(mItems.get(position));
            Tools.swapFragment(requireActivity(), InstanceManageFragment.class,
                    InstanceManageFragment.TAG, null);
        });

        createButton.setOnClickListener(v -> Tools.swapFragment(requireActivity(),
                ProfileTypeSelectFragment.class, ProfileTypeSelectFragment.TAG, null));

        loadInstances();
    }

    private void loadInstances() {
        PojavApplication.sExecutorService.execute(() -> {
            try {
                final Instances instances = Instances.loadDisplay();
                Tools.runOnUiThread(() -> {
                    mItems.clear();
                    mItems.addAll(instances.list);
                    mAdapter.notifyDataSetChanged();
                });
            } catch (IOException e) {
                Tools.showErrorRemote(e);
            }
        });
    }
}
