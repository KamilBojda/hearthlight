package haven;

/* The entry point of the single jar. A double-clicked jar gets no Java
 * options, so set here what the official launcher gives the client,
 * before anything draws a window: no Java2D display scaling (with it the
 * OpenGL view stays black on Windows at 125% or 150% scaling), and no
 * Direct3D or DirectDraw use by Java2D on Windows (it can fight with the
 * OpenGL view). Options given on the command line are left alone. */
public class Launch {
    private static void def(String key, String val) {
	if(System.getProperty(key) == null)
	    System.setProperty(key, val);
    }

    public static void main(String[] args) {
	def("sun.java2d.uiScale.enabled", "false");
	def("java.net.preferIPv6Addresses", "system");
	if(System.getProperty("os.name", "").toLowerCase().startsWith("windows")) {
	    def("sun.java2d.d3d", "false");
	    def("sun.java2d.noddraw", "true");
	}
	Client.main(args);
    }
}
