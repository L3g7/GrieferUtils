/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.api.misc.os.impl;

import com.sun.jna.*;
import com.sun.jna.Structure.FieldOrder;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser;
import dev.l3g7.griefer_utils.core.api.BugReporter;
import dev.l3g7.griefer_utils.core.api.bridges.Bridge;
import dev.l3g7.griefer_utils.core.api.bridges.Bridge.ExclusiveTo;
import dev.l3g7.griefer_utils.core.api.file_provider.Singleton;
import dev.l3g7.griefer_utils.core.api.misc.os.OS;
import dev.l3g7.griefer_utils.core.api.misc.os.impl.Windows.Comdlg32.OpenFileName;
import dev.l3g7.griefer_utils.core.api.reflection.Reflection;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.Display;

import javax.imageio.ImageIO;
import java.io.File;
import java.util.Arrays;
import java.util.stream.Collectors;

import static dev.l3g7.griefer_utils.core.api.bridges.Bridge.Version.LABY_4;
import static dev.l3g7.griefer_utils.core.api.bridges.Bridge.Version.WINDOWS;

@Bridge
@Singleton
@ExclusiveTo(WINDOWS)
public class Windows implements OS {

	@Override
	public @Nullable String getWindowMaximizeErrorMessage() {
		return null;
	}

	@Override
	public void maximizeWindow() {
		if (LABY_4.isActive()) {
			OS.super.maximizeWindow();
			return;
		}

		long handle = Reflection.invoke(Reflection.invoke(Display.class, "getImplementation"), "getHwnd");

		HWND hwnd = new HWND(new Pointer(handle));

		User32.ShowWindow(hwnd, WinUser.SW_SHOWMAXIMIZED);
		User32.SetForegroundWindow(hwnd);
		User32.SetActiveWindow(hwnd);
	}

	@Override
	public @Nullable File chooseImageFile() {
		String[] allowedFileTypes = ImageIO.getReaderFileSuffixes();
		String filterStr = Arrays.stream(allowedFileTypes).map(f -> "*." + f).collect(Collectors.joining(";"));

		OpenFileName params = new OpenFileName();
		params.lpstrFile = new Memory(1041);
		params.lpstrFile.clear(1041);
		params.nMaxFile = 260;
		params.lpstrFilter = new WString("Bild\0" + filterStr + "\0\0");

		if (Comdlg32.GetOpenFileNameW(params)) {
			String path;
			if (LABY_4.isActive())
				path = params.lpstrFile.getWideString(0);
			else
				path = Reflection.invoke(params.lpstrFile, "getString", 0L, true);
			return new File(path);
		}

		int error = Comdlg32.CommDlgExtendedError();
		if (error != 0) // Selection was aborted by the user
			BugReporter.reportError("GetOpenFileName failed with error " + error);

		return null;
	}

	// We can't use JNA's builtin User32 because it doesn't have SetActiveWindow
	public static class User32 {

		static {
			Native.register("user32");
		}

		public static native HWND SetActiveWindow(HWND hwnd);

		public static native boolean SetForegroundWindow(HWND hwnd);

		public static native boolean ShowWindow(HWND hwnd, int nCmdShow);

	}

	public static class Comdlg32 {

		static {
			Native.register("comdlg32");
		}

		public static native boolean GetOpenFileNameW(OpenFileName params);

		public static native int CommDlgExtendedError();

		@SuppressWarnings("unused")
		@FieldOrder({
			"lStructSize", "hwndOwner", "hInstance", "lpstrFilter", "lpstrCustomFilter", "nMaxCustFilter",
			"nFilterIndex", "lpstrFile", "nMaxFile", "lpstrDialogTitle", "nMaxDialogTitle", "lpstrInitialDir",
			"lpstrTitle", "Flags", "nFileOffset", "nFileExtension", "lpstrDefExt", "lCustData", "lpfnHook",
			"lpTemplateName"
		})
		public static class OpenFileName extends Structure {

			public OpenFileName() {
				lStructSize = size();
			}

			public int lStructSize;
			public Pointer hwndOwner;
			public Pointer hInstance;
			public WString lpstrFilter;
			public WString lpstrCustomFilter;
			public int nMaxCustFilter;
			public int nFilterIndex;
			public Pointer lpstrFile;
			public int nMaxFile;
			public String lpstrDialogTitle;
			public int nMaxDialogTitle;
			public WString lpstrInitialDir;
			public WString lpstrTitle;
			public int Flags;
			public short nFileOffset;
			public short nFileExtension;
			public String lpstrDefExt;
			public Pointer lCustData;
			public Pointer lpfnHook;
			public Pointer lpTemplateName;

		}

	}

}