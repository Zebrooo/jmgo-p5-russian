package org.jmgo.remote;

import android.accessibilityservice.AccessibilityService;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Presses remote-control buttons and fills text fields through a host accessibility service,
 * the only non-system way to do both in every app.
 */
final class AccessibilityRemoteDevice implements RemoteRouter.Device {
    private static final int MAX_NODES = 1500;
    /** Finger travel, in screen pixels, that makes one scroll step. */
    private static final int SCROLL_STEP_PX = 220;

    private final AccessibilityService service;
    private final PointerOverlay pointer;
    private final boolean touchInjection;
    private final ScrollAccumulator scrollSteps = new ScrollAccumulator(SCROLL_STEP_PX);

    AccessibilityRemoteDevice(AccessibilityService service) {
        this.service = service;
        this.pointer = new PointerOverlay(service);
        PackageManager packages = service.getPackageManager();
        // The system drops injected touches on devices that declare no touch input at all.
        this.touchInjection = packages.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
                || packages.hasSystemFeature(PackageManager.FEATURE_FAKETOUCH);
    }

    @Override public boolean movePointer(int dx, int dy) { return pointer.move(dx, dy); }

    @Override
    public boolean tap() {
        if (touchInjection) return pointer.tap();
        pointer.show();
        AccessibilityNodeInfo target = nodeAt(pointer.x(), pointer.y(), CLICKABLE);
        if (target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
        // Web pages often leave "clickable" off elements that still react to a click, so try
        // whatever is under the cursor, then what contains it.
        AccessibilityNodeInfo node = nodeAt(pointer.x(), pointer.y(), ANY);
        for (int depth = 0; node != null && depth < 4; depth++) {
            if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
            node = node.getParent();
        }
        return false;
    }

    @Override
    public boolean scroll(int dx, int dy) {
        if (touchInjection) return pointer.scroll(dx, dy);
        ScrollAccumulator.Step step = scrollSteps.add(dx, dy);
        if (step == ScrollAccumulator.Step.NONE) return true;
        AccessibilityNodeInfo target = nodeAt(pointer.x(), pointer.y(), SCROLLABLE);
        if (target == null) return true;
        target.performAction(scrollAction(step));
        return true;
    }

    private static int scrollAction(ScrollAccumulator.Step step) {
        switch (step) {
            case FORWARD: return AccessibilityNodeInfo.ACTION_SCROLL_FORWARD;
            case BACKWARD: return AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
            case LEFT: return AccessibilityAction.ACTION_SCROLL_LEFT.getId();
            default: return AccessibilityAction.ACTION_SCROLL_RIGHT.getId();
        }
    }

    @Override
    public boolean launch(AppShortcut shortcut) {
        Intent intent = service.getPackageManager().getLeanbackLaunchIntentForPackage(shortcut.packageName());
        if (intent == null) {
            intent = service.getPackageManager().getLaunchIntentForPackage(shortcut.packageName());
        }
        if (intent == null) return false;
        try {
            service.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    @Override
    public String describeScreen() {
        StringBuilder out = new StringBuilder();
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        if (root == null) return "no active window\n";
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        Rect bounds = new Rect();
        int visited = 0;
        while (!queue.isEmpty() && visited++ < MAX_NODES) {
            AccessibilityNodeInfo node = queue.poll();
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.add(child);
            }
            if (!node.isVisibleToUser()) continue;
            boolean interesting = node.isClickable() || node.isFocusable() || node.isEditable()
                    || node.isScrollable() || node.getText() != null
                    || node.getContentDescription() != null;
            if (!interesting) continue;
            node.getBoundsInScreen(bounds);
            out.append(bounds.toShortString())
                    .append(node.isClickable() ? " click" : "")
                    .append(node.isFocusable() ? " focus" : "")
                    .append(node.isFocused() ? " FOCUSED" : "")
                    .append(node.isEditable() ? " edit" : "")
                    .append(node.isScrollable() ? " scroll" : "")
                    .append(" | ").append(node.getClassName())
                    .append(" | text=").append(node.getText())
                    .append(" | desc=").append(node.getContentDescription())
                    .append(" | id=").append(node.getViewIdResourceName())
                    .append('\n');
        }
        return out.toString();
    }

    private static final Matcher CLICKABLE = new Matcher() {
        @Override public boolean matches(AccessibilityNodeInfo node) { return node.isClickable(); }
    };
    private static final Matcher ANY = new Matcher() {
        @Override public boolean matches(AccessibilityNodeInfo node) { return true; }
    };
    private static final Matcher SCROLLABLE = new Matcher() {
        @Override public boolean matches(AccessibilityNodeInfo node) { return node.isScrollable(); }
    };

    /** The smallest matching node under the point: the innermost one is what the user aims at. */
    private AccessibilityNodeInfo nodeAt(int x, int y, Matcher matcher) {
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        if (root == null) return null;
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        AccessibilityNodeInfo best = null;
        long bestArea = Long.MAX_VALUE;
        Rect bounds = new Rect();
        int visited = 0;
        while (!queue.isEmpty() && visited++ < MAX_NODES) {
            AccessibilityNodeInfo node = queue.poll();
            node.getBoundsInScreen(bounds);
            // A parent that does not contain the point cannot have a visible child that does.
            if (!bounds.contains(x, y)) continue;
            if (node.isVisibleToUser() && matcher.matches(node)) {
                long area = (long) bounds.width() * bounds.height();
                if (area <= bestArea) {
                    bestArea = area;
                    best = node;
                }
            }
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.add(child);
            }
        }
        return best;
    }

    void destroy() { pointer.destroy(); }

    @Override
    public boolean openLink(String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            service.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    @Override
    public boolean press(RemoteCommand command) {
        switch (command) {
            case UP: return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DPAD_UP);
            case DOWN: return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DPAD_DOWN);
            case LEFT: return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DPAD_LEFT);
            case RIGHT: return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DPAD_RIGHT);
            case OK: return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DPAD_CENTER);
            case BACK: return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
            case HOME: return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME);
            case VOLUME_UP: return adjustVolume(AudioManager.ADJUST_RAISE);
            case VOLUME_DOWN: return adjustVolume(AudioManager.ADJUST_LOWER);
            case MUTE: return adjustVolume(AudioManager.ADJUST_TOGGLE_MUTE);
            case PLAY_PAUSE: return mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            default: return false;
        }
    }

    @Override
    public boolean enterText(String text, boolean submit) {
        AccessibilityNodeInfo field = findEditableField();
        if (field == null) return typeOnScreenKeyboard(text, submit);
        Bundle arguments = new Bundle();
        arguments.putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        if (!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)) return false;
        if (submit && field.getActionList().contains(AccessibilityAction.ACTION_IME_ENTER)) {
            field.performAction(AccessibilityAction.ACTION_IME_ENTER.getId());
        }
        return true;
    }

    /** The field with input focus, else the first visible editable field on screen. */
    private AccessibilityNodeInfo findEditableField() {
        AccessibilityNodeInfo focused = service.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (usable(focused)) return focused;
        return find(new Matcher() {
            @Override public boolean matches(AccessibilityNodeInfo node) { return usable(node); }
        });
    }

    /**
     * Fallback for apps without an editable field: presses the keys of the keyboard the app
     * draws itself. Returns false when the screen has no such keyboard.
     */
    private boolean typeOnScreenKeyboard(String text, boolean submit) {
        if (text.isEmpty()) return false;
        Keyboard keyboard = scanKeyboard();
        if (keyboard.keys.isEmpty()) return false;
        // Shown only while the box holds text, so one press replaces any previous query.
        press(keyboard.clear);
        int typed = 0;
        for (int i = 0; i < text.length(); i++) {
            char character = Character.toLowerCase(text.charAt(i));
            if (!press(keyboard.keys.get(character))) {
                // The letter may live on another layout (Cyrillic, Latin, digits): try each
                // layout key until one brings the letter up.
                boolean found = false;
                for (int option = 0; option < keyboard.layoutSwitches.size() && !found; option++) {
                    if (!press(keyboard.layoutSwitches.get(option))) continue;
                    Keyboard switched = scanKeyboard();
                    if (switched.keys.isEmpty()) continue;
                    keyboard = switched;
                    found = press(keyboard.keys.get(character));
                }
                if (!found) continue;
            }
            typed++;
        }
        if (typed == 0) return false;
        if (submit) press(keyboard.submit);
        return true;
    }

    /** Keys of an app-drawn keyboard, collected in one walk: walking the tree is the slow part. */
    private static final class Keyboard {
        final HashMap<Character, AccessibilityNodeInfo> keys = new HashMap<>();
        AccessibilityNodeInfo clear;
        AccessibilityNodeInfo submit;
        final ArrayList<AccessibilityNodeInfo> layoutSwitches = new ArrayList<>();
        /** Clickable keys that show only an icon, top to bottom. */
        final ArrayList<AccessibilityNodeInfo> iconKeys = new ArrayList<>();
    }

    private Keyboard scanKeyboard() {
        Keyboard keyboard = new Keyboard();
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        if (root == null) return keyboard;
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        int visited = 0;
        while (!queue.isEmpty() && visited++ < MAX_NODES) {
            AccessibilityNodeInfo node = queue.poll();
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.add(child);
            }
            if (!node.isVisibleToUser()) continue;
            CharSequence text = node.getText();
            CharSequence description = node.getContentDescription();
            if (text == null && description == null) {
                if (node.isClickable() && node.getChildCount() == 0) keyboard.iconKeys.add(node);
                continue;
            }
            if (text != null && text.length() == 1) {
                char character = Character.toLowerCase(text.charAt(0));
                if (!keyboard.keys.containsKey(character)) keyboard.keys.put(character, node);
            } else if (KeyLabel.types(text, description, ' ')) {
                if (!keyboard.keys.containsKey(' ')) keyboard.keys.put(' ', node);
            } else if (keyboard.clear == null && KeyLabel.isClear(text, description)) {
                keyboard.clear = node;
            } else if (keyboard.submit == null && KeyLabel.isSubmit(text, description)) {
                keyboard.submit = node;
            } else if (KeyLabel.isLayoutSwitch(text)) {
                keyboard.layoutSwitches.add(node);
            }
        }
        if (!keyboard.keys.isEmpty() && !keyboard.keys.containsKey(' ')) {
            AccessibilityNodeInfo space = unlabeledSpace(keyboard);
            if (space != null) keyboard.keys.put(' ', space);
        }
        return keyboard;
    }

    /**
     * Rutube TV draws backspace, space and shift as bare icons stacked in one column beside
     * the letters, with nothing for accessibility to read. Space is the middle one.
     */
    private static AccessibilityNodeInfo unlabeledSpace(Keyboard keyboard) {
        int top = Integer.MAX_VALUE;
        int bottom = Integer.MIN_VALUE;
        Rect bounds = new Rect();
        for (AccessibilityNodeInfo key : keyboard.keys.values()) {
            key.getBoundsInScreen(bounds);
            top = Math.min(top, bounds.top);
            bottom = Math.max(bottom, bounds.bottom);
        }
        ArrayList<AccessibilityNodeInfo> column = new ArrayList<>();
        ArrayList<Integer> centers = new ArrayList<>();
        for (AccessibilityNodeInfo key : keyboard.iconKeys) {
            key.getBoundsInScreen(bounds);
            if (bounds.centerY() < top || bounds.centerY() > bottom) continue;
            int at = 0;
            while (at < centers.size() && centers.get(at) < bounds.centerY()) at++;
            column.add(at, key);
            centers.add(at, bounds.centerY());
        }
        return IconKeyColumn.spaceIndex(column.size()) < 0
                ? null : column.get(IconKeyColumn.spaceIndex(column.size()));
    }

    private static boolean press(AccessibilityNodeInfo label) {
        AccessibilityNodeInfo target = clickable(label);
        return target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    private interface Matcher {
        boolean matches(AccessibilityNodeInfo node);
    }

    /** The node itself, an ancestor, or an overlapping sibling: whichever takes the click. */
    private static AccessibilityNodeInfo clickable(AccessibilityNodeInfo label) {
        if (label == null) return null;
        Rect labelBounds = new Rect();
        label.getBoundsInScreen(labelBounds);
        AccessibilityNodeInfo node = label;
        for (int depth = 0; node != null && depth < 4; depth++) {
            if (node.isClickable()) return node;
            AccessibilityNodeInfo parent = node.getParent();
            if (parent == null) return null;
            Rect bounds = new Rect();
            for (int i = 0; i < parent.getChildCount(); i++) {
                AccessibilityNodeInfo sibling = parent.getChild(i);
                if (sibling == null || !sibling.isClickable()) continue;
                sibling.getBoundsInScreen(bounds);
                if (bounds.contains(labelBounds.centerX(), labelBounds.centerY())) return sibling;
            }
            node = parent;
        }
        return null;
    }

    private AccessibilityNodeInfo find(Matcher matcher) {
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        if (root == null) return null;
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        int visited = 0;
        while (!queue.isEmpty() && visited++ < MAX_NODES) {
            AccessibilityNodeInfo node = queue.poll();
            if (node.isVisibleToUser() && matcher.matches(node)) return node;
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.add(child);
            }
        }
        return null;
    }

    private static boolean usable(AccessibilityNodeInfo node) {
        return node != null && node.isEditable() && node.isEnabled()
                && node.isVisibleToUser() && !node.isPassword();
    }

    private boolean adjustVolume(int direction) {
        AudioManager audio = (AudioManager) service.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null) return false;
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
        return true;
    }

    private boolean mediaKey(int keyCode) {
        AudioManager audio = (AudioManager) service.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null) return false;
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
        return true;
    }
}
