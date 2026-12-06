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

package haven;

import haven.render.*;
import haven.render.Model.Indices;
import java.nio.*;
import java.awt.Color;

/* A ground ring like the one the game draws to show the range of
 * objects: a translucent wall around a circle with a line along its
 * edge, following the terrain and the object it is attached to. */
public class RangeRing extends Sprite {
    static final Pipe.Op wallmat = new BaseColor(new Color(192, 0, 0, 110));
    static final Pipe.Op edgemat = Pipe.Op.compose(new BaseColor(new Color(255, 40, 40)), new States.LineWidth(4));
    private final Gob gob;
    private final VertexBuf.VertexData posa;
    private final VertexBuf vbuf;
    private final Model wall, edge;
    private final float r;
    private Pipe.Op wmat = wallmat, emat = edgemat;
    private Coord2d last = null;

    /* A ring in another colour: the wall translucent, the edge solid. */
    public RangeRing(Owner owner, Resource res, Gob gob, float r, Color col) {
	this(owner, res, gob, r);
	wmat = new BaseColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 90));
	emat = Pipe.Op.compose(new BaseColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 255)), new States.LineWidth(3));
    }

    public RangeRing(Owner owner, Resource res, Gob gob, float r) {
	super(owner, res);
	this.gob = gob;
	this.r = r;
	int n = Math.max(24, (int)(2 * Math.PI * r / 11.0));
	FloatBuffer posb = Utils.wfbuf(n * 3 * 2);
	FloatBuffer nrmb = Utils.wfbuf(n * 3 * 2);
	for(int i = 0; i < n; i++) {
	    float s = (float)Math.sin(2 * Math.PI * i / n);
	    float c = (float)Math.cos(2 * Math.PI * i / n);
	    posb.put(i * 3, c * r).put(i * 3 + 1, s * r).put(i * 3 + 2, 10);
	    posb.put((n + i) * 3, c * r).put((n + i) * 3 + 1, s * r).put((n + i) * 3 + 2, -10);
	    nrmb.put(i * 3, c).put(i * 3 + 1, s).put(i * 3 + 2, 0);
	    nrmb.put((n + i) * 3, c).put((n + i) * 3 + 1, s).put((n + i) * 3 + 2, 0);
	}
	VertexBuf.VertexData posa = new VertexBuf.VertexData(posb);
	VertexBuf.NormalData nrma = new VertexBuf.NormalData(nrmb);
	VertexBuf vbuf = new VertexBuf(posa, nrma);
	this.wall = new Model(Model.Mode.TRIANGLES, vbuf.data(), new Indices(n * 6, NumberFormat.UINT16, DataBuffer.Usage.STATIC, this::wallidx));
	this.edge = new Model(Model.Mode.LINE_STRIP, vbuf.data(), new Indices(n + 1, NumberFormat.UINT16, DataBuffer.Usage.STATIC, this::edgeidx));
	this.posa = posa;
	this.vbuf = vbuf;
    }

    private FillBuffer wallidx(Indices dst, Environment env) {
	FillBuffer ret = env.fillbuf(dst);
	ShortBuffer buf = ret.push().asShortBuffer();
	for(int i = 0, n = dst.n / 6; i < n; i++) {
	    int b = i * 6;
	    buf.put(b, (short)i).put(b + 1, (short)(i + n)).put(b + 2, (short)((i + 1) % n));
	    buf.put(b + 3, (short)(i + n)).put(b + 4, (short)(((i + 1) % n) + n)).put(b + 5, (short)((i + 1) % n));
	}
	return(ret);
    }

    private FillBuffer edgeidx(Indices dst, Environment env) {
	FillBuffer ret = env.fillbuf(dst);
	ShortBuffer buf = ret.push().asShortBuffer();
	for(int i = 0; i < dst.n - 1; i++)
	    buf.put(i, (short)i);
	buf.put(dst.n - 1, (short)0);
	return(ret);
    }

    /* Follow the terrain around the ring's center. */
    private void setz(Render g, Coord2d c) {
	FloatBuffer posb = posa.data;
	int n = posa.size() / 2;
	try {
	    Glob glob = gob.glob;
	    float bz = (float)glob.map.getcz(c.x, c.y);
	    for(int i = 0; i < n; i++) {
		float z = (float)glob.map.getcz(c.x + posb.get(i * 3), c.y - posb.get(i * 3 + 1)) - bz;
		posb.put(i * 3 + 2, z + 10);
		posb.put((n + i) * 3 + 2, z - 10);
	    }
	} catch(Loading e) {
	    return;
	}
	vbuf.update(g);
    }

    public void gtick(Render g) {
	Coord2d c = gob.rc;
	if((last == null) || !last.equals(c)) {
	    setz(g, c);
	    last = c;
	}
    }

    public void added(RenderTree.Slot slot) {
	slot.ostate(Pipe.Op.compose(Rendered.postpfx,
				    new States.Facecull(States.Facecull.Mode.NONE),
				    Location.goback("gobx")));
	slot.add(wall, wmat);
	slot.add(edge, emat);
    }
}
