/*
 *  This file is part of the Haven & Hearth game client.
 *  Copyright (C) 2009 Fredrik Tolf <fredrik@dolda2000.com>, and
 *                     Björn Johannessen <johannessen.bjorn@gmail.com>
 *
 *  Redistribution and/or modification of this file is subject to the
 *  terms of the GNU Lesser General Public License, version 3, as
 *  published by the Free Software Foundation.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  Other parts of this source tree adhere to other copying
 *  rights. Please see the file `COPYING' in the root directory of the
 *  source tree for details.
 *
 *  A copy the GNU Lesser General Public License is distributed along
 *  with the source tree of which this file is a part in the file
 *  `doc/LPGL-3'. If it is missing for any reason, please see the Free
 *  Software Foundation's website at <http://www.fsf.org/>, or write
 *  to the Free Software Foundation, Inc., 59 Temple Place, Suite 330,
 *  Boston, MA 02111-1307 USA
 */

package haven.resutil;

import haven.*;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.image.BufferedImage;

public class Curiosity extends ItemInfo.Tip implements GItem.ColorInfo {
    public final Color better = new Color(0, 255, 0, 64), worse = new Color(255, 0, 0, 64);
    public final int exp, mw, enc, time;
    public final UI ui;

    public Curiosity(Owner owner, int exp, int mw, int enc, int time) {
	super(owner);
	this.exp = exp;
	this.mw = mw;
	this.enc = enc;
	this.time = time;
	UI ui = null;
	Widget wdg = owner.fcontext(Widget.class, false);
	if(wdg != null && (wdg.getparent(SAttrWnd.class) != null))
	    ui = wdg.ui;
	this.ui = ui;
    }

    static String[] units = {"s", "m", "h", "d"};
    static int[] div = {60, 60, 24};
    static String timefmt(int time) {
	if(HlOpts.realcurio)
	    time = (int)(time / HlOpts.SERVER_RATIO);
	int[] vals = new int[units.length];
	vals[0] = time;
	for(int i = 0; i < div.length; i++) {
	    vals[i + 1] = vals[i] / div[i];
	    vals[i] = vals[i] % div[i];
	}
	StringBuilder buf = new StringBuilder();
	for(int i = units.length - 1; i >= 0; i--) {
	    if(vals[i] > 0) {
		if(buf.length() > 0)
		    buf.append(' ');
		buf.append(vals[i]);
		buf.append(units[i]);
	    }
	}
	return(buf.toString());
    }

    public BufferedImage tipimg() {
	StringBuilder buf = new StringBuilder();
	if(exp > 0)
	    buf.append(String.format("Learning points: $col[192,192,255]{%s} ($col[192,192,255]{%s}/h)\n", Utils.thformat(exp), Utils.thformat(Math.round(lph(exp / (time / 3600.0))))));
	if(time > 0)
	    buf.append(String.format("Study time: $col[192,255,192]{%s}\n", timefmt(time)));
	if(HlOpts.curiorem) {
	    int rem = remaining();
	    if(rem >= 0)
		buf.append(String.format("Remaining: $col[255,224,192]{%s}\n", timefmt(rem)));
	}
	if(HlOpts.curiolph && (exp > 0) && (time > 0) && (mw > 0))
	    buf.append(String.format("LP/H/Weight: $col[192,255,255]{%s}\n", Utils.thformat(Math.round(lph(exp / (time / 3600.0)) / mw))));
	if(mw > 0)
	    buf.append(String.format("Mental weight: $col[255,192,255]{%d}\n", mw));
	if(enc > 0)
	    buf.append(String.format("Experience cost: $col[255,255,192]{%d}\n", enc));
	return(RichText.render(buf.toString(), 0).img);
    }

    /* Learning points per hour, in real hours if that is how the times are shown. */
    static double lph(double perserverhour) {
	return(HlOpts.realcurio ? (perserverhour * HlOpts.SERVER_RATIO) : perserverhour);
    }

    /* The study time left in server seconds, or -1 when it is not being studied. */
    public int remaining() {
	if(!(owner instanceof GItem) || (time <= 0))
	    return(-1);
	GItem item = (GItem)owner;
	/* Only the study's meter is the study; a curiosity elsewhere (a
	 * brain in a pickling crock) has a meter of something else. */
	if(!item.instudy())
	    return(-1);
	double meter = 0;
	try {
	    if(item.meter > 0) {
		meter = item.meter / 100.0;
	    } else {
		GItem.MeterInfo m = ItemInfo.find(GItem.MeterInfo.class, item.info());
		meter = (m != null) ? m.meter() : 0;
	    }
	} catch(Loading l) {
	    return(-1);
	}
	if(meter <= 0)
	    return(-1);
	long elapsed = (long)(HlOpts.SERVER_RATIO * (System.currentTimeMillis() - item.meterUpdated) / 1000);
	return((int)Math.max(0, ((long)((1.0 - meter) * time)) - elapsed));
    }

    /* e.g. "1:05" or "42": real time, as the icon shows it. */
    public static String shorttime(int serversecs) {
	int t = (int)(serversecs / HlOpts.SERVER_RATIO);
	if(t >= 60) {
	    if(t > 3600)
		t = t / 60;
	    return(String.format("%d:%02d", t / 60, t % 60));
	}
	return(String.format("%02d", t));
    }

    public Color olcol() {
	Object tip = (ui == null) ? null : ui.lasttip;
	if(tip instanceof ItemInfo.InfoTip) {
	    Curiosity that = ItemInfo.find(Curiosity.class, ((ItemInfo.InfoTip)tip).info());
	    if(that != null) {
		double crate = (double)that.exp / (double)that.time;
		double trate = (double)this.exp / (double)this.time;
		if(Debug.ff)
		    Debug.dump(trate, crate);
		double ε = 0.5 / 3600.0;
		if(trate < crate - ε)
		    return(worse);
		if(trate > crate + ε)
		    return(better);
	    }
	}
	return(null);
    }
}
