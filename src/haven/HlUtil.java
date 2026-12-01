package haven;

/* Small helpers shared by the client's tools. */
public class HlUtil {
    /* The action with the given resource name, e.g. "paginae/act/atk". */
    public static MenuGrid.Pagina pagina(GameUI gui, String res) {
	if((gui.menu == null) || (res == null) || res.isEmpty())
	    return(null);
	synchronized(gui.menu.paginae) {
	    for(MenuGrid.Pagina p : gui.menu.paginae) {
		try {
		    if(res.equals(p.res().name))
			return(p);
		} catch(Loading l) {
		}
	    }
	}
	return(null);
    }
}
