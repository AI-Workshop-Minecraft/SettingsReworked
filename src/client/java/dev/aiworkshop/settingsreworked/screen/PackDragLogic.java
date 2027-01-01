package dev.aiworkshop.settingsreworked.screen;

/**
 * Pure index math for pack drag and drop, kept separate from the
 * screen so it can be unit tested without Minecraft classes.
 *
 * Selected packs are displayed top = highest priority. A drop target
 * is expressed as "insert before the entry currently at beforeIndex",
 * or beforeIndex == size for "drop at the very bottom".
 */
public final class PackDragLogic {

	private PackDragLogic() {
	}

	/**
	 * Index the dragged entry should end up at in a list of {@code size}
	 * entries when dropped before {@code beforeIndex}. When the entry
	 * currently sits above the drop point, removing it shifts the
	 * target up by one.
	 */
	public static int desiredIndex(int currentIndex, int beforeIndex, int size) {
		int clampedBefore = Math.max(0, Math.min(beforeIndex, size));
		int desired = currentIndex < clampedBefore ? clampedBefore - 1 : clampedBefore;
		return Math.max(0, Math.min(desired, size - 1));
	}

	/**
	 * Insert index inside a column for a mouse Y position: the row
	 * boundary nearest to the cursor, 0..count.
	 */
	public static int insertIndexAt(int mouseYInList, int scrollOffset, int rowHeight,
			int count) {
		if (rowHeight <= 0 || count <= 0) {
			return 0;
		}
		int index = (mouseYInList + scrollOffset + rowHeight / 2) / rowHeight;
		return Math.max(0, Math.min(index, count));
	}
}
