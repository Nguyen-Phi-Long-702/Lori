package com.example.lori.view;

import android.os.Bundle;

import androidx.annotation.IdRes;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

final class NavigationActions {
    private NavigationActions() {}

    static boolean open(Fragment source, @IdRes int action) {
        return open(source, action, null);
    }

    static boolean open(Fragment source, @IdRes int action, Bundle args) {
        if (!source.isAdded() || source.getView() == null || source.getParentFragmentManager().isStateSaved()) {
            return false;
        }
        NavController controller = NavHostFragment.findNavController(source);
        NavDestination current = controller.getCurrentDestination();
        if (current == null || current.getAction(action) == null) return false;
        controller.navigate(action, args);
        return true;
    }
}
