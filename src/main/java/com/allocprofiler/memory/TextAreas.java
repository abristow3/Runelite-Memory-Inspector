package com.allocprofiler.memory;

import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import javax.swing.JTextArea;
import javax.swing.UIManager;

/**
 * Read-only text styled like a label, for the inspector's summaries and legends.
 */
final class TextAreas
{
	private TextAreas()
	{
	}

	/** Text kept on the lines it was given. */
	static JTextArea plain(String text)
	{
		JTextArea area = new JTextArea(text);
		area.setEditable(false);
		area.setFocusable(false);
		area.setOpaque(false);
		area.setBorder(null);
		area.setFont(UIManager.getFont("Label.font"));
		area.setForeground(UIManager.getColor("Label.foreground"));
		return area;
	}

	/** Text that wraps at word boundaries to the width the layout gives it. */
	static JTextArea wrapping(String text)
	{
		JTextArea area = plain(text);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		// Its height depends on its width, which is only known after layout,
		// so lay the parent out again whenever the width changes.
		area.addComponentListener(new ComponentAdapter()
		{
			private int lastWidth = -1;

			@Override
			public void componentResized(ComponentEvent e)
			{
				if (area.getWidth() != lastWidth)
				{
					lastWidth = area.getWidth();
					area.revalidate();
				}
			}
		});
		return area;
	}
}
